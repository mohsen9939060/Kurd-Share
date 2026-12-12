package app.kurdshare.core.pairing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class FrameIOTest {
    @Test
    fun roundTrip() {
        val out = ByteArrayOutputStream()
        FrameIO.writeFrame(out, "abc".toByteArray())
        FrameIO.writeFrame(out, ByteArray(0))
        val input = ByteArrayInputStream(out.toByteArray())
        assertArrayEquals("abc".toByteArray(), FrameIO.readFrame(input, 100))
        assertEquals(0, FrameIO.readFrame(input, 100).size)
    }

    @Test
    fun headerIsBigEndianLength() {
        val out = ByteArrayOutputStream()
        FrameIO.writeFrame(out, ByteArray(258))
        val bytes = out.toByteArray()
        assertEquals(262, bytes.size)
        assertEquals(listOf<Byte>(0, 0, 1, 2), bytes.take(4))
    }

    @Test
    fun oversizedOrNegativeLengthIsRejected() {
        for (header in listOf(byteArrayOf(0, 0, 0x27, 0x11), byteArrayOf(0x7F, -1, -1, -1), byteArrayOf(-1, -1, -1, -1))) {
            try {
                FrameIO.readFrame(ByteArrayInputStream(header + ByteArray(20)), 10_000)
                fail("Expected FrameException")
            } catch (expected: FrameException) {
                // ok
            }
        }
    }

    @Test
    fun truncatedFrameIsAnEndOfStream() {
        val out = ByteArrayOutputStream()
        FrameIO.writeFrame(out, ByteArray(50))
        val cut = out.toByteArray().copyOf(30)
        try {
            FrameIO.readFrame(ByteArrayInputStream(cut), 100)
            fail("Expected EOFException")
        } catch (expected: EOFException) {
            // ok
        }
    }
}
