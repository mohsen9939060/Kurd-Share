package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.SecureChannel
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real transfer engine on both ends, over real loopback sockets and real encryption. */
class TransferSessionTest {
    private fun completed(state: TransferState) = state is TransferState.Completed
    private fun failed(state: TransferState, error: TransferError) = state is TransferState.Failed && state.error == error

    private fun transfer(data: ByteArray, config: TransferSession.Config = TransferSession.Config(), name: String = "photo.jpg"): MemorySink {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, config, acceptInto(sink))
            val sender = Peer(pair.a, config)
            assertTrue(sender.session.send(MemorySource(name, data)))
            val sent = sender.awaitState("sender completed") { it is TransferState.Completed || it is TransferState.Failed }
            val received = receiver.awaitState("receiver completed") { it is TransferState.Completed || it is TransferState.Failed }
            assertTrue("sender: $sent", completed(sent))
            assertTrue("receiver: $received", completed(received))
            assertEquals(Direction.SENDING, (sent as TransferState.Completed).direction)
            assertEquals(Direction.RECEIVING, (received as TransferState.Completed).direction)
            assertEquals("saved.bin", received.savedName)
            assertEquals("the saved location is reported to the UI", "mem://saved.bin", received.savedUri)
            assertEquals(data.size.toLong(), received.size)
            assertTrue(sink.committed)
            assertFalse(sink.aborted)
            sender.session.close()
            receiver.session.close()
            return sink
        }
    }

    @Test
    fun smallFileArrivesIntact() {
        val data = randomBytes(100_000)
        assertArrayEquals(data, transfer(data).buffer.toByteArray())
    }

    @Test
    fun emptyFileWorks() {
        assertEquals(0, transfer(ByteArray(0), name = "empty.txt").buffer.size())
    }

    @Test
    fun sizesAroundTheChunkBoundary() {
        val config = TransferSession.Config(chunkSize = 1000)
        for (size in listOf(1, 999, 1000, 1001, 3000, 12_345)) {
            val data = randomBytes(size, seed = size.toLong())
            assertArrayEquals("size $size", data, transfer(data, config).buffer.toByteArray())
        }
    }

    @Test
    fun fiveMegabytesWithProgress() {
        val data = randomBytes(5 * 1024 * 1024)
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, TransferSession.Config(progressIntervalMillis = 0), acceptInto(sink))
            val sender = Peer(pair.a, TransferSession.Config(progressIntervalMillis = 0))
            sender.session.send(MemorySource("big.bin", data, readLimit = 64 * 1024))
            sender.awaitState("sent") { it is TransferState.Completed || it is TransferState.Failed }
            receiver.awaitState("received") { it is TransferState.Completed || it is TransferState.Failed }
            assertArrayEquals(data, sink.buffer.toByteArray())
            val fractions = receiver.states.filterIsInstance<TransferState.Receiving>().map { it.progress.doneBytes }
            assertTrue("progress must be reported", fractions.isNotEmpty())
            assertEquals("progress never goes backwards", fractions.sorted(), fractions)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun twoFilesInARowThenTheOtherDirection() {
        ChannelPair().use { pair ->
            val sinkB = MemorySink()
            val sinkA = MemorySink()
            val b = Peer(pair.b, policy = acceptInto(sinkB))
            val a = Peer(pair.a, policy = acceptInto(sinkA))
            val first = randomBytes(5000, 1)
            a.session.send(MemorySource("one.bin", first))
            a.awaitState("one done") { completed(it) }
            b.awaitState("one received") { completed(it) }
            a.session.acknowledge(); b.session.acknowledge()
            assertEquals(TransferState.Idle, a.state)

            val reverse = randomBytes(7000, 2)
            val sinkA2 = MemorySink()
            // b -> a with a fresh sink for a
            val a2 = a // same session; the policy writes into sinkA
            b.session.send(MemorySource("back.bin", reverse))
            b.awaitState("back done") { completed(it) }
            a2.awaitState("back received") { completed(it) }
            assertArrayEquals(first, sinkB.buffer.toByteArray())
            assertArrayEquals(reverse, sinkA.buffer.toByteArray())
            assertEquals(0, sinkA2.buffer.size())
            a.session.close(); b.session.close()
        }
    }

    @Test
    fun receiverDeclines() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b) { _, decision -> decision.decline() }
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("no.bin", randomBytes(100)))
            assertTrue(failed(sender.awaitState("declined") { it is TransferState.Failed }, TransferError.DECLINED))
            assertEquals(TransferState.Idle, receiver.awaitState("idle") { it is TransferState.Idle })
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun noSpaceIsReportedToBothSides() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b) { _, d -> d.accept { SinkResult.Rejected(TransferError.NO_SPACE) } }
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("huge.bin", randomBytes(100)))
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.NO_SPACE))
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.NO_SPACE))
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun senderCancelsInTheMiddle() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            val gate = CountDownLatch(1)
            sender.session.send(MemorySource("slow.bin", randomBytes(200_000), pauseAfterBytes = 20_000, gate = gate))
            receiver.awaitState("receiving") { it is TransferState.Receiving && it.progress.doneBytes > 0 }
            sender.session.cancel()
            gate.countDown()
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.CANCELLED_BY_ME))
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.CANCELLED_BY_PEER))
            assertTrue("partial file must be thrown away", sink.aborted)
            assertFalse(sink.committed)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun receiverCancelsInTheMiddle() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            val gate = CountDownLatch(1)
            sender.session.send(MemorySource("slow.bin", randomBytes(200_000), pauseAfterBytes = 20_000, gate = gate))
            receiver.awaitState("receiving") { it is TransferState.Receiving && it.progress.doneBytes > 0 }
            receiver.session.cancel()
            gate.countDown()
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.CANCELLED_BY_ME))
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.CANCELLED_BY_PEER))
            assertTrue(sink.aborted)
            assertFalse(sink.committed)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun cancelWhileWaitingForAnAnswer() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b) { _, _ -> /* never answers */ }
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("x.bin", randomBytes(10)))
            receiver.awaitState("incoming") { it is TransferState.IncomingOffer }
            sender.session.cancel()
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.CANCELLED_BY_ME))
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.CANCELLED_BY_PEER))
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun unreadableSourceFailsBothSides() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("bad.bin", randomBytes(100_000), failAtBytes = 5000))
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.SOURCE_UNREADABLE))
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.CANCELLED_BY_PEER))
            assertTrue(sink.aborted)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun storageErrorWhileWritingFailsBothSides() {
        ChannelPair().use { pair ->
            val sink = MemorySink(failWriteAfter = 3000)
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("full.bin", randomBytes(300_000)))
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.STORAGE))
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.CANCELLED_BY_PEER))
            assertTrue(sink.aborted)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun connectionDropsMidTransfer() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            val gate = CountDownLatch(1)
            sender.session.send(MemorySource("x.bin", randomBytes(200_000), pauseAfterBytes = 20_000, gate = gate))
            receiver.awaitState("receiving") { it is TransferState.Receiving && it.progress.doneBytes > 0 }
            pair.clientSocket.close()
            gate.countDown()
            assertTrue(failed(receiver.awaitState("receiver") { it is TransferState.Failed }, TransferError.NETWORK))
            assertTrue(failed(sender.awaitState("sender") { it is TransferState.Failed }, TransferError.NETWORK))
            assertTrue(sink.aborted)
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun unansweredOfferTimesOut() {
        ChannelPair().use { pair ->
            val sender = Peer(pair.a, TransferSession.Config(answerTimeoutMillis = 300))
            sender.session.send(MemorySource("x.bin", randomBytes(10)))
            assertTrue(failed(sender.awaitState("timeout") { it is TransferState.Failed }, TransferError.TIMEOUT))
            // the silent peer first got the OFFER, and is then told to forget it
            assertEquals(MessageType.OFFER, pair.b.receive().type)
            assertEquals(MessageType.CANCEL, pair.b.receive().type)
            sender.session.close()
        }
    }

    @Test
    fun undecidedOfferExpiresAsDeclined() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b, TransferSession.Config(decisionTimeoutMillis = 300)) { _, _ -> /* user never answers */ }
            val sender = Peer(pair.a)
            sender.session.send(MemorySource("x.bin", randomBytes(10)))
            assertTrue(failed(sender.awaitState("declined") { it is TransferState.Failed }, TransferError.DECLINED))
            assertEquals(TransferState.Idle, receiver.awaitState("idle") { it is TransferState.Idle })
            sender.session.close(); receiver.session.close()
        }
    }

    @Test
    fun sendWhileBusyIsRefusedLocally() {
        ChannelPair().use { pair ->
            val sender = Peer(pair.a, TransferSession.Config(answerTimeoutMillis = 5_000))
            assertTrue(sender.session.send(MemorySource("one.bin", randomBytes(10))))
            assertFalse(sender.session.send(MemorySource("two.bin", randomBytes(10))))
            sender.session.close()
        }
    }

    // ------------------------------------------------------------ a misbehaving peer (raw messages)

    private fun rawOffer(channel: SecureChannel, name: String, size: Long) =
        channel.send(MessageType.OFFER, TransferWire.encodeOffer(Offer(name, size, "x/y")))

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)

    @Test
    fun wrongHashIsRejectedAndTheFileIsDiscarded() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            rawOffer(pair.a, "x.bin", 10)
            assertEquals(MessageType.ACCEPT, pair.a.receive().type)
            pair.a.send(MessageType.DATA, ByteArray(10) { 1 })
            pair.a.send(MessageType.DONE, ByteArray(32) { 9 })
            val result = pair.a.receive()
            assertEquals(MessageType.RESULT, result.type)
            assertEquals(0.toByte(), result.body[0])
            assertTrue(failed(receiver.awaitState("failed") { it is TransferState.Failed }, TransferError.VERIFY_FAILED))
            assertTrue(sink.aborted)
            assertFalse(sink.committed)
            receiver.session.close()
        }
    }

    @Test
    fun fewerBytesThanOfferedFailsVerification() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            rawOffer(pair.a, "x.bin", 10)
            pair.a.receive() // ACCEPT
            val partial = ByteArray(5) { 2 }
            pair.a.send(MessageType.DATA, partial)
            pair.a.send(MessageType.DONE, sha(partial))
            assertEquals(0.toByte(), pair.a.receive().body[0])
            assertTrue(failed(receiver.awaitState("failed") { it is TransferState.Failed }, TransferError.VERIFY_FAILED))
            assertTrue(sink.aborted)
            receiver.session.close()
        }
    }

    @Test
    fun moreBytesThanOfferedIsAProtocolError() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            rawOffer(pair.a, "x.bin", 5)
            pair.a.receive() // ACCEPT
            pair.a.send(MessageType.DATA, ByteArray(6))
            assertEquals(MessageType.CANCEL, pair.a.receive().type)
            assertTrue(failed(receiver.awaitState("failed") { it is TransferState.Failed }, TransferError.PROTOCOL))
            assertTrue(sink.aborted)
            receiver.session.close()
        }
    }

    @Test
    fun dataWithoutAnAcceptedOfferIsAProtocolError() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b)
            pair.a.send(MessageType.DATA, ByteArray(3))
            assertEquals(MessageType.CANCEL, pair.a.receive().type)
            receiver.session.close()
        }
    }

    @Test
    fun secondOfferWhileBusyGetsDeclinedAsBusy() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            rawOffer(pair.a, "one.bin", 100)
            assertEquals(MessageType.ACCEPT, pair.a.receive().type)
            rawOffer(pair.a, "two.bin", 100)
            val answer = pair.a.receive()
            assertEquals(MessageType.DECLINE, answer.type)
            assertEquals(DeclineReason.BUSY, answer.body[0])
            receiver.session.close()
        }
    }

    @Test
    fun maliciousFileNamesAreCleanedBeforeTheUserSeesThem() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b) { _, d -> d.decline() }
            rawOffer(pair.a, "../../system/evil.sh", 1)
            val offer = receiver.offers.poll(15, TimeUnit.SECONDS)!!
            assertEquals("evil.sh", offer.name)
            receiver.session.close()
        }
    }

    @Test
    fun garbageOfferIsRefused() {
        ChannelPair().use { pair ->
            val receiver = Peer(pair.b)
            pair.a.send(MessageType.OFFER, byteArrayOf(0, 5, 1))
            assertEquals(MessageType.CANCEL, pair.a.receive().type)
            assertEquals(TransferState.Idle, receiver.state)
            receiver.session.close()
        }
    }

    @Test
    fun aStalledTransferTimesOut() {
        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, TransferSession.Config(stallTimeoutMillis = 700), acceptInto(sink))
            rawOffer(pair.a, "x.bin", 1000)
            pair.a.receive() // ACCEPT, then the peer goes silent
            assertTrue(failed(receiver.awaitState("stall") { it is TransferState.Failed }, TransferError.TIMEOUT))
            assertTrue(sink.aborted)
            receiver.session.close()
        }
    }
}
