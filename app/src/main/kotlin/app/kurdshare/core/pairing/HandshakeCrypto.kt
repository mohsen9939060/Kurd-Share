package app.kurdshare.core.pairing

import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.KeyAgreement

/** The peer sent something that cannot be a valid handshake (bad key, same key as ours, ...). */
class HandshakeException(message: String) : GeneralSecurityException(message)

/** Result of the key exchange: the short code both users compare, and one AES key per direction. */
class SessionSecrets(val code: String, val sendKey: ByteArray, val receiveKey: ByteArray)

/** Short code derivation (4 decimal digits shown on both phones). */
object ShortCode {
    const val DIGITS = 4

    fun format(bytes: ByteArray, digits: Int = DIGITS): String {
        require(bytes.size >= 4) { "Need at least 4 bytes" }
        var value = 0L
        for (i in 0 until 4) value = (value shl 8) or (bytes[i].toLong() and 0xFF)
        var modulus = 1L
        repeat(digits) { modulus *= 10 }
        return (value % modulus).toString().padStart(digits, '0')
    }
}

/**
 * Ephemeral ECDH (P-256) key exchange with HKDF-SHA256.
 * Both phones hash the two public keys (client first) into a transcript. The short code and both
 * session keys come from the shared secret salted with that transcript, so anyone who sits between
 * the phones and swaps keys makes the two codes differ. The users compare the codes.
 */
object HandshakeCrypto {
    private const val CURVE = "secp256r1"
    private const val LABEL = "KurdShare/1"
    private const val KEY_LENGTH = 32

    private val referenceParams by lazy { (generateKeyPair().public as ECPublicKey).params }

    fun generateKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(CURVE))
        return generator.generateKeyPair()
    }

    /** Decodes a peer key and rejects anything that is not an EC key on exactly P-256. */
    fun decodePublicKey(encoded: ByteArray): PublicKey {
        val key = try {
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(encoded))
        } catch (error: GeneralSecurityException) {
            throw HandshakeException("Invalid public key")
        }
        val ec = key as? ECPublicKey ?: throw HandshakeException("Not an EC key")
        if (ec.params.curve != referenceParams.curve || ec.params.order != referenceParams.order) {
            throw HandshakeException("Wrong curve")
        }
        return key
    }

    fun derive(role: LinkRole, ownPrivate: PrivateKey, ownPublic: ByteArray, peerPublic: ByteArray): SessionSecrets {
        if (ownPublic.contentEquals(peerPublic)) throw HandshakeException("Peer sent our own key")
        val peerKey = decodePublicKey(peerPublic)
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(ownPrivate)
        agreement.doPhase(peerKey, true)
        val secret = agreement.generateSecret()

        val clientPublic = if (role == LinkRole.CLIENT) ownPublic else peerPublic
        val serverPublic = if (role == LinkRole.CLIENT) peerPublic else ownPublic
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(LABEL.toByteArray(Charsets.UTF_8))
        for (key in listOf(clientPublic, serverPublic)) {
            digest.update(byteArrayOf((key.size shr 8).toByte(), key.size.toByte()))
            digest.update(key)
        }
        val transcript = digest.digest()

        val pseudoRandomKey = Hkdf.extract(transcript, secret)
        fun expand(info: String, length: Int) = Hkdf.expand(pseudoRandomKey, info.toByteArray(Charsets.UTF_8), length)
        val code = ShortCode.format(expand("code", 4))
        val clientToServer = expand("key client-to-server", KEY_LENGTH)
        val serverToClient = expand("key server-to-client", KEY_LENGTH)
        return if (role == LinkRole.CLIENT) {
            SessionSecrets(code, sendKey = clientToServer, receiveKey = serverToClient)
        } else {
            SessionSecrets(code, sendKey = serverToClient, receiveKey = clientToServer)
        }
    }
}
