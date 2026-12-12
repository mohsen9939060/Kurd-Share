package app.kurdshare.core.pairing

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class HandshakeCryptoTest {
    @Test
    fun honestPhonesGetTheSameCodeAndMatchingKeys() {
        val a = HandshakeCrypto.generateKeyPair()
        val b = HandshakeCrypto.generateKeyPair()
        val client = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, b.public.encoded)
        val server = HandshakeCrypto.derive(LinkRole.SERVER, b.private, b.public.encoded, a.public.encoded)
        assertEquals(client.code, server.code)
        assertArrayEquals(client.sendKey, server.receiveKey)
        assertArrayEquals(client.receiveKey, server.sendKey)
        assertFalse("the two directions must use different keys", client.sendKey.contentEquals(client.receiveKey))
    }

    @Test
    fun codeIsFourDigits() {
        repeat(20) {
            val a = HandshakeCrypto.generateKeyPair()
            val b = HandshakeCrypto.generateKeyPair()
            val code = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, b.public.encoded).code
            assertTrue("bad code: $code", Regex("\\d{4}").matches(code))
        }
    }

    @Test
    fun differentSessionsGiveDifferentKeys() {
        val a = HandshakeCrypto.generateKeyPair()
        val b = HandshakeCrypto.generateKeyPair()
        val c = HandshakeCrypto.generateKeyPair()
        val one = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, b.public.encoded)
        val two = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, c.public.encoded)
        assertFalse(one.sendKey.contentEquals(two.sendKey))
    }

    @Test
    fun aManInTheMiddleEndsUpWithDifferentKeysOnEachSide() {
        // M swaps keys in both directions: A talks to M's first key, B talks to M's second key.
        val a = HandshakeCrypto.generateKeyPair()
        val b = HandshakeCrypto.generateKeyPair()
        val m1 = HandshakeCrypto.generateKeyPair()
        val m2 = HandshakeCrypto.generateKeyPair()
        val seenByA = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, m1.public.encoded)
        val seenByB = HandshakeCrypto.derive(LinkRole.SERVER, b.private, b.public.encoded, m2.public.encoded)
        assertFalse("A and B must not share a key", seenByA.sendKey.contentEquals(seenByB.receiveKey))
        assertFalse(seenByA.receiveKey.contentEquals(seenByB.sendKey))
    }

    @Test
    fun rolesChangeTheTranscript() {
        // Using the wrong role on one side must not silently work.
        val a = HandshakeCrypto.generateKeyPair()
        val b = HandshakeCrypto.generateKeyPair()
        val client = HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, b.public.encoded)
        val wrongServer = HandshakeCrypto.derive(LinkRole.CLIENT, b.private, b.public.encoded, a.public.encoded)
        assertFalse(client.sendKey.contentEquals(wrongServer.receiveKey))
    }

    private fun expectRejected(block: () -> Unit) {
        try {
            block()
            fail("Expected HandshakeException")
        } catch (expected: HandshakeException) {
            // ok
        }
    }

    @Test
    fun rejectsGarbageKeys() {
        val a = HandshakeCrypto.generateKeyPair()
        expectRejected { HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, ByteArray(91) { 7 }) }
        expectRejected { HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, ByteArray(0)) }
    }

    @Test
    fun rejectsKeysOnAnotherCurve() {
        val a = HandshakeCrypto.generateKeyPair()
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp384r1"))
        val other = generator.generateKeyPair()
        expectRejected { HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, other.public.encoded) }
    }

    @Test
    fun rejectsOurOwnKeyEchoedBack() {
        val a = HandshakeCrypto.generateKeyPair()
        expectRejected { HandshakeCrypto.derive(LinkRole.CLIENT, a.private, a.public.encoded, a.public.encoded) }
    }

    @Test
    fun shortCodeFormatting() {
        assertEquals("0000", ShortCode.format(byteArrayOf(0, 0, 0, 0)))
        assertEquals("0007", ShortCode.format(byteArrayOf(0, 0, 0, 7)))
        assertEquals("1234", ShortCode.format(byteArrayOf(0, 0, 0x04.toByte(), 0xD2.toByte()))) // 1234
        assertEquals("7295", ShortCode.format(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))) // 4294967295 % 10000
        assertEquals("123456", ShortCode.format(byteArrayOf(0, 0x01, 0xE2.toByte(), 0x40), digits = 6)) // 123456
    }
}
