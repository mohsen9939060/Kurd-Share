package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.SecureChannel
import app.kurdshare.core.pairing.SecureCodec
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.fail

/** Two secure channels connected through a real loopback TCP connection (keys are fixed: pairing is tested elsewhere). */
class ChannelPair : Closeable {
    val clientSocket: Socket
    val serverSocket: Socket
    val a: SecureChannel
    val b: SecureChannel

    init {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { listener ->
            clientSocket = Socket(InetAddress.getLoopbackAddress(), listener.localPort)
            serverSocket = listener.accept()
        }
        clientSocket.soTimeout = 15_000
        serverSocket.soTimeout = 15_000
        val k1 = ByteArray(32) { (it + 1).toByte() }
        val k2 = ByteArray(32) { (it + 101).toByte() }
        a = SecureChannel(clientSocket.getInputStream(), clientSocket.getOutputStream(), SecureCodec(k1, k2), clientSocket)
        b = SecureChannel(serverSocket.getInputStream(), serverSocket.getOutputStream(), SecureCodec(k2, k1), serverSocket)
    }

    override fun close() {
        clientSocket.close()
        serverSocket.close()
    }
}

fun waitUntil(timeoutMillis: Long = 15_000, what: String = "condition", condition: () -> Boolean) {
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    while (System.nanoTime() < deadline) {
        if (condition()) return
        Thread.sleep(10)
    }
    fail("Timed out waiting for $what")
}

class MemorySource(
    override val name: String,
    val data: ByteArray,
    override val mime: String = "application/octet-stream",
    private val pauseAfterBytes: Long = Long.MAX_VALUE,
    val gate: CountDownLatch? = null,
    private val failAtBytes: Long = -1,
    private val readLimit: Int = 4096,
) : FileSource {
    override val size: Long get() = data.size.toLong()

    override fun open(): InputStream = object : InputStream() {
        var position = 0
        override fun read(): Int = throw UnsupportedOperationException()
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (position >= data.size) return -1
            if (failAtBytes in 0..position) throw IOException("simulated read error")
            if (gate != null && position >= pauseAfterBytes) gate.await(15, TimeUnit.SECONDS)
            val count = minOf(len, data.size - position, readLimit)
            System.arraycopy(data, position, b, off, count)
            position += count
            return count
        }
    }
}

class MemorySink(private val failWriteAfter: Long = -1) : FileSink {
    val buffer = ByteArrayOutputStream()
    @Volatile var committed = false
    @Volatile var aborted = false

    override fun open(): OutputStream = object : OutputStream() {
        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (failWriteAfter >= 0 && buffer.size() >= failWriteAfter) throw IOException("simulated disk full")
            buffer.write(b, off, len)
        }
    }

    override fun commit(): String? {
        committed = true
        return "saved.bin"
    }

    override fun location(): String? = if (committed) "mem://saved.bin" else null

    override fun abort() {
        aborted = true
    }
}

/** A session plus everything it reported, with a policy for incoming offers. */
class Peer(channel: SecureChannel, config: TransferSession.Config = TransferSession.Config(), private val policy: (Offer, TransferSession.OfferDecision) -> Unit = { _, _ -> }) {
    val states = CopyOnWriteArrayList<TransferState>()
    val offers = LinkedBlockingQueue<Offer>()
    val session: TransferSession = TransferSession(
        channel,
        object : TransferSession.Listener {
            override fun onState(state: TransferState) { states.add(state) }
            override fun onIncomingOffer(offer: Offer, decision: TransferSession.OfferDecision) {
                offers.add(offer)
                Thread { policy(offer, decision) }.start() // like the UI: answers from another thread
            }
        },
        config,
    ).also { it.start() }

    val state: TransferState get() = session.currentState

    fun awaitState(what: String, timeoutMillis: Long = 15_000, matches: (TransferState) -> Boolean): TransferState {
        waitUntil(timeoutMillis, what) { matches(session.currentState) }
        return session.currentState
    }
}

fun acceptInto(sink: MemorySink): (Offer, TransferSession.OfferDecision) -> Unit =
    { _, decision -> decision.accept { SinkResult.Ready(sink) } }

fun randomBytes(size: Int, seed: Long = 42): ByteArray = ByteArray(size).also { java.util.Random(seed).nextBytes(it) }
