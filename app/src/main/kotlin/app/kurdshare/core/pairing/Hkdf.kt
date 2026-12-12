package app.kurdshare.core.pairing

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** HKDF-SHA256 as defined in RFC 5869 (checked against the RFC test vectors in the unit tests). */
object Hkdf {
    private const val ALGORITHM = "HmacSHA256"
    const val HASH_LENGTH = 32

    fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(ALGORITHM)
        // The RFC treats an empty key as a block of zeros (SecretKeySpec rejects empty keys).
        mac.init(SecretKeySpec(if (key.isEmpty()) ByteArray(HASH_LENGTH) else key, ALGORITHM))
        return mac.doFinal(data)
    }

    fun extract(salt: ByteArray, inputKeyMaterial: ByteArray): ByteArray = hmac(salt, inputKeyMaterial)

    fun expand(pseudoRandomKey: ByteArray, info: ByteArray, length: Int): ByteArray {
        require(length in 1..255 * HASH_LENGTH) { "Invalid HKDF output length: $length" }
        val output = ByteArray(length)
        var previous = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            previous = hmac(pseudoRandomKey, previous + info + byteArrayOf(counter.toByte()))
            val count = minOf(previous.size, length - offset)
            System.arraycopy(previous, 0, output, offset, count)
            offset += count
            counter++
        }
        return output
    }

    fun derive(inputKeyMaterial: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray =
        expand(extract(salt, inputKeyMaterial), info, length)
}
