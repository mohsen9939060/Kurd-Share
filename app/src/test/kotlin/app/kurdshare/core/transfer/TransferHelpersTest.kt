package app.kurdshare.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FileNamesTest {
    @Test
    fun normalNamesStay() {
        assertEquals("photo.jpg", FileNames.sanitize("photo.jpg"))
        assertEquals("عکس خانوادگی.jpg", FileNames.sanitize("عکس خانوادگی.jpg"))
        assertEquals("console.txt", FileNames.sanitize("console.txt"))
    }

    @Test
    fun pathsAreStripped() {
        assertEquals("passwd", FileNames.sanitize("../../etc/passwd"))
        assertEquals("a.txt", FileNames.sanitize("C:\\Users\\x\\a.txt"))
        assertEquals("c.txt", FileNames.sanitize("a/b\\c.txt"))
        assertEquals("file", FileNames.sanitize("some/folder/"))
    }

    @Test
    fun hiddenAndEmptyNames() {
        assertEquals("hidden", FileNames.sanitize(".hidden"))
        assertEquals("file", FileNames.sanitize("...."))
        assertEquals("file", FileNames.sanitize(""))
        assertEquals("file", FileNames.sanitize("   "))
        assertEquals("a.txt", FileNames.sanitize("  a.txt  "))
    }

    @Test
    fun badCharactersAreReplaced() {
        assertEquals("bad" + "_".repeat(7) + "name.txt", FileNames.sanitize("bad<>:\"|?*name.txt"))
        assertEquals("a_b_c", FileNames.sanitize("a\u0000b\nc"))
    }

    @Test
    fun reservedWindowsNames() {
        assertEquals("_CON", FileNames.sanitize("CON"))
        assertEquals("_con.txt", FileNames.sanitize("con.txt"))
        assertEquals("_COM1.dat", FileNames.sanitize("COM1.dat"))
    }

    @Test
    fun longNamesKeepTheExtensionAndFitTheLimit() {
        val ascii = FileNames.sanitize("a".repeat(300) + ".jpg")
        assertTrue(ascii.toByteArray(Charsets.UTF_8).size <= FileNames.MAX_BYTES)
        assertTrue(ascii.endsWith(".jpg"))

        val persian = FileNames.sanitize("ک".repeat(200) + ".pdf")
        assertTrue(persian.toByteArray(Charsets.UTF_8).size <= FileNames.MAX_BYTES)
        assertTrue(persian.endsWith(".pdf"))
        assertFalse(persian.contains('\uFFFD'))

        val emoji = FileNames.sanitize("😀".repeat(100) + ".txt")
        assertTrue(emoji.toByteArray(Charsets.UTF_8).size <= FileNames.MAX_BYTES)
        assertTrue("no half emoji", emoji.indices.none { emoji[it].isHighSurrogate() && (it + 1 >= emoji.length || !emoji[it + 1].isLowSurrogate()) })
    }

    @Test
    fun uniqueNamesGetANumber() {
        val taken = setOf("a.txt", "a (1).txt", "b")
        assertEquals("c.txt", FileNames.unique("c.txt") { it in taken })
        assertEquals("a (2).txt", FileNames.unique("a.txt") { it in taken })
        assertEquals("b (1)", FileNames.unique("b") { it in taken })
    }
}

class SpeedMeterTest {
    @Test
    fun speedFromASlidingWindow() {
        var now = 0L
        val meter = SpeedMeter(clock = { now })
        assertEquals(0L, meter.record(0))                       // one sample: unknown
        now = 1_000_000_000L
        assertEquals(1_000_000L, meter.record(1_000_000))        // 1 MB in 1 s
        now = 2_000_000_000L
        assertEquals(1_500_000L, meter.record(3_000_000))        // 3 MB in 2 s
        now = 10_000_000_000L
        assertEquals(0L, meter.record(3_000_000))                // nothing for a long time
    }

    @Test
    fun tooShortWindowGivesZero() {
        var now = 0L
        val meter = SpeedMeter(clock = { now })
        meter.record(0)
        now = 50_000_000L // 50 ms
        assertEquals(0L, meter.record(10_000_000))
    }
}

class ProgressTest {
    @Test
    fun fractionAndEta() {
        val p = Progress("x", 1000, 250, 50)
        assertEquals(0.25f, p.fraction, 0.0001f)
        assertEquals(15L, p.etaSeconds)
        assertNull(Progress("x", 1000, 250, 0).etaSeconds)
        assertNull(Progress("x", 1000, 1000, 50).etaSeconds)
        assertEquals(1f, Progress("x", 0, 0, 0).fraction, 0f)
    }
}

class TransferWireTest {
    @Test
    fun offerRoundTrip() {
        for (offer in listOf(Offer("photo.jpg", 123456789012L, "image/jpeg"), Offer("عکس.png", 0, ""), Offer("😀.txt", 1, "text/plain"))) {
            assertEquals(offer, TransferWire.decodeOffer(TransferWire.encodeOffer(offer)))
        }
    }

    private fun expectWireError(body: ByteArray) {
        try {
            TransferWire.decodeOffer(body)
            fail("Expected WireException")
        } catch (expected: WireException) {
            // ok
        }
    }

    @Test
    fun brokenOffersAreRejected() {
        expectWireError(ByteArray(0))
        expectWireError(byteArrayOf(0, 5, 1))                                 // name longer than the data
        expectWireError(byteArrayOf(0x7F, 0x7F) + ByteArray(50))              // absurd name length
        val good = TransferWire.encodeOffer(Offer("a", 5, "b"))
        expectWireError(good + byteArrayOf(1))                                // trailing garbage
        expectWireError(good.copyOf(good.size - 1))                           // truncated
        val negative = good.copyOf()
        negative[3 + 0] = 0x80.toByte()                                       // sets the sign bit of the size
        expectWireError(negative)
    }

    @Test
    fun declineReasonsMapBothWays() {
        for (error in listOf(TransferError.BUSY, TransferError.NO_SPACE, TransferError.STORAGE)) {
            assertEquals(error, DeclineReason.toError(DeclineReason.fromError(error)))
        }
        assertEquals(TransferError.DECLINED, DeclineReason.toError(DeclineReason.USER))
        assertEquals(TransferError.DECLINED, DeclineReason.toError(99))
    }
}
