package app.kurdshare.core.pairing

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

/** One decrypted message: a type byte and a body. */
class ChannelMessage(val type: Byte, val body: ByteArray)

/**
 * Encrypted message pipe over a stream pair. Messages are `[type][body]` encrypted with [SecureCodec]
 * and sent as frames. Later steps (file transfer) put their messages on this channel.
 */
class SecureChannel(
    private val input: InputStream,
    private val output: OutputStream,
    private val codec: SecureCodec,
    private val onClose: Closeable? = null,
) : Closeable {
    private val writeLock = Any()
    private val readLock = Any()

    fun send(type: Byte, body: ByteArray = ByteArray(0)) {
        require(body.size <= MAX_BODY) { "Message too large" }
        synchronized(writeLock) {
            // Encrypting and writing under one lock keeps counters and wire order identical.
            FrameIO.writeFrame(output, codec.encrypt(byteArrayOf(type) + body))
        }
    }

    fun receive(): ChannelMessage = synchronized(readLock) {
        val plain = codec.decrypt(FrameIO.readFrame(input, MAX_FRAME))
        if (plain.isEmpty()) throw SecureChannelException("Empty message")
        ChannelMessage(plain[0], plain.copyOfRange(1, plain.size))
    }

    override fun close() {
        onClose?.close()
    }

    companion object {
        const val MAX_BODY = 1024 * 1024
        private const val MAX_FRAME = MAX_BODY + 1 + 16
    }
}
