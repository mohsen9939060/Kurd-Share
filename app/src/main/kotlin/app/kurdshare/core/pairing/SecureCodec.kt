package app.kurdshare.core.pairing

import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Decryption failed (tampering, replay, wrong key) or the stream is malformed. The connection must be dropped. */
class SecureChannelException(message: String) : GeneralSecurityException(message)

/**
 * AES-256-GCM with one key per direction and a strictly increasing message counter as nonce.
 * A replayed, reordered, modified or foreign message fails to decrypt. Safe to use from two threads
 * (one sending, one receiving).
 */
class SecureCodec(sendKey: ByteArray, receiveKey: ByteArray) {
    private val sendSpec = SecretKeySpec(sendKey, "AES")
    private val receiveSpec = SecretKeySpec(receiveKey, "AES")
    private val sendLock = Any()
    private val receiveLock = Any()
    private var sendCounter = 0L
    private var receiveCounter = 0L

    fun encrypt(plain: ByteArray): ByteArray = synchronized(sendLock) {
        check(sendCounter < Long.MAX_VALUE) { "Message counter exhausted" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, sendSpec, GCMParameterSpec(TAG_BITS, nonce(sendCounter)))
        val encrypted = cipher.doFinal(plain)
        sendCounter++
        encrypted
    }

    fun decrypt(data: ByteArray): ByteArray = synchronized(receiveLock) {
        if (data.size < TAG_BITS / 8) throw SecureChannelException("Message too short")
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, receiveSpec, GCMParameterSpec(TAG_BITS, nonce(receiveCounter)))
            val plain = cipher.doFinal(data)
            receiveCounter++ // only after a message was accepted
            plain
        } catch (error: GeneralSecurityException) {
            throw SecureChannelException("Message rejected")
        }
    }

    /** 12-byte GCM nonce: four zero bytes followed by the big-endian counter. */
    private fun nonce(counter: Long): ByteArray {
        val nonce = ByteArray(12)
        for (i in 0 until 8) nonce[11 - i] = (counter shr (8 * i)).toByte()
        return nonce
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
