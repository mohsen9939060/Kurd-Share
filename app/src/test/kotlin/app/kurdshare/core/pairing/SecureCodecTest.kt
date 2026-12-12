package app.kurdshare.core.pairing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SecureCodecTest {
    private val keyA = ByteArray(32) { it.toByte() }
    private val keyB = ByteArray(32) { (100 + it).toByte() }

    private fun pair(): Pair<SecureCodec, SecureCodec> =
        SecureCodec(keyA, keyB) to SecureCodec(keyB, keyA) // sender and receiver with mirrored keys

    private fun expectRejected(block: () -> Unit) {
        try {
            block()
            org.junit.Assert.fail("Expected SecureChannelException")
        } catch (expected: SecureChannelException) {
            // ok
        }
    }

    @Test
    fun roundTripManyMessages() {
        val (sender, receiver) = pair()
        for (i in 0 until 50) {
            val plain = ByteArray(i * 37) { (it + i).toByte() }
            assertArrayEquals(plain, receiver.decrypt(sender.encrypt(plain)))
        }
    }

    @Test
    fun emptyMessageWorks() {
        val (sender, receiver) = pair()
        assertEquals(0, receiver.decrypt(sender.encrypt(ByteArray(0))).size)
    }

    @Test
    fun samePlaintextGivesDifferentCiphertexts() {
        val (sender, _) = pair()
        val plain = "same".toByteArray()
        assertFalse(sender.encrypt(plain).contentEquals(sender.encrypt(plain)))
    }

    @Test
    fun replayedMessageIsRejected() {
        val (sender, receiver) = pair()
        val message = sender.encrypt("pay".toByteArray())
        receiver.decrypt(message)
        expectRejected { receiver.decrypt(message) }
    }

    @Test
    fun reorderedMessagesAreRejected() {
        val (sender, receiver) = pair()
        val first = sender.encrypt("one".toByteArray())
        val second = sender.encrypt("two".toByteArray())
        expectRejected { receiver.decrypt(second) }
        // a failed attempt does not advance the counter, so the right order still works
        assertArrayEquals("one".toByteArray(), receiver.decrypt(first))
        assertArrayEquals("two".toByteArray(), receiver.decrypt(second))
    }

    @Test
    fun modifiedMessageIsRejected() {
        val (sender, receiver) = pair()
        val message = sender.encrypt("hello world".toByteArray())
        for (position in listOf(0, message.size / 2, message.size - 1)) {
            val tampered = message.copyOf()
            tampered[position] = (tampered[position].toInt() xor 1).toByte()
            expectRejected { receiver.decrypt(tampered) }
        }
    }

    @Test
    fun tooShortOrForeignMessagesAreRejected() {
        val (_, receiver) = pair()
        expectRejected { receiver.decrypt(ByteArray(5)) }
        val stranger = SecureCodec(ByteArray(32) { 9 }, ByteArray(32) { 8 })
        expectRejected { receiver.decrypt(stranger.encrypt("hi".toByteArray())) }
    }

    @Test
    fun channelRoundTripOverStreams() {
        val wire = ByteArrayOutputStream()
        val sender = SecureChannel(ByteArrayInputStream(ByteArray(0)), wire, SecureCodec(keyA, keyB))
        sender.send(7, "body".toByteArray())
        sender.send(9)
        val receiver = SecureChannel(ByteArrayInputStream(wire.toByteArray()), ByteArrayOutputStream(), SecureCodec(keyB, keyA))
        val first = receiver.receive()
        assertEquals(7.toByte(), first.type)
        assertArrayEquals("body".toByteArray(), first.body)
        val second = receiver.receive()
        assertEquals(9.toByte(), second.type)
        assertEquals(0, second.body.size)
    }

    @Test
    fun channelDetectsBitFlipOnTheWire() {
        val wire = ByteArrayOutputStream()
        SecureChannel(ByteArrayInputStream(ByteArray(0)), wire, SecureCodec(keyA, keyB)).send(1, "secret".toByteArray())
        val bytes = wire.toByteArray()
        bytes[bytes.size - 3] = (bytes[bytes.size - 3].toInt() xor 0x40).toByte()
        val receiver = SecureChannel(ByteArrayInputStream(bytes), ByteArrayOutputStream(), SecureCodec(keyB, keyA))
        expectRejected { receiver.receive() }
    }
}
