package app.kurdshare.core.pairing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks our HKDF against the official RFC 5869 test vectors. */
class HkdfTest {
    private fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    @Test
    fun rfc5869TestCase1() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val info = hex("f0f1f2f3f4f5f6f7f8f9")
        val prk = Hkdf.extract(salt, ikm)
        assertEquals("077709362c2e32df0ddc3f0dc47bba6390b6c73bb50f9c3122ec844ad7c2b3e5", prk.toHex())
        assertEquals(
            "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
            Hkdf.expand(prk, info, 42).toHex(),
        )
    }

    @Test
    fun rfc5869TestCase3EmptySaltAndInfo() {
        val ikm = ByteArray(22) { 0x0b }
        val prk = Hkdf.extract(ByteArray(0), ikm)
        assertEquals("19ef24a32c717b167f33a91d6f648bdf96596776afdb6377ac434c1c293ccb04", prk.toHex())
        assertEquals(
            "8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d9d201395faa4b61a96c8",
            Hkdf.derive(ikm, ByteArray(0), ByteArray(0), 42).toHex(),
        )
    }

    @Test
    fun differentInfoGivesDifferentKeys() {
        val prk = Hkdf.extract(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        val a = Hkdf.expand(prk, "a".toByteArray(), 32)
        val b = Hkdf.expand(prk, "b".toByteArray(), 32)
        assertEquals(32, a.size)
        assertEquals(false, a.contentEquals(b))
        assertArrayEquals(a, Hkdf.expand(prk, "a".toByteArray(), 32))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTooLongOutput() {
        Hkdf.expand(ByteArray(32), ByteArray(0), 255 * 32 + 1)
    }
}
