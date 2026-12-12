package app.kurdshare.core.pairing

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** A frame violates the wire format (for example it announces an absurd size). */
class FrameException(message: String) : IOException(message)

/** Length-prefixed frames: 4 bytes big-endian length, then that many bytes. */
object FrameIO {
    fun writeFrame(output: OutputStream, payload: ByteArray) {
        val frame = ByteArray(4 + payload.size)
        frame[0] = (payload.size ushr 24).toByte()
        frame[1] = (payload.size ushr 16).toByte()
        frame[2] = (payload.size ushr 8).toByte()
        frame[3] = payload.size.toByte()
        System.arraycopy(payload, 0, frame, 4, payload.size)
        output.write(frame) // one write, so frames from different threads never interleave
        output.flush()
    }

    fun readFrame(input: InputStream, maxBytes: Int): ByteArray {
        val header = readExactly(input, 4)
        val length = ((header[0].toInt() and 0xFF) shl 24) or
            ((header[1].toInt() and 0xFF) shl 16) or
            ((header[2].toInt() and 0xFF) shl 8) or
            (header[3].toInt() and 0xFF)
        if (length < 0 || length > maxBytes) throw FrameException("Frame size $length is not allowed")
        return readExactly(input, length)
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read < 0) throw EOFException("Connection closed")
            offset += read
        }
        return buffer
    }
}
