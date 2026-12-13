package app.kurdshare.core.transfer

import java.nio.ByteBuffer

/** The bytes on the wire do not describe a valid message. */
class WireException(message: String) : Exception(message)

/** Message types used on the encrypted channel (1 and 2 belong to pairing). */
object MessageType {
    const val OFFER: Byte = 0x20
    const val ACCEPT: Byte = 0x21
    const val DECLINE: Byte = 0x22
    const val DATA: Byte = 0x23
    const val DONE: Byte = 0x24
    const val RESULT: Byte = 0x25
    const val CANCEL: Byte = 0x26
}

/** Reason byte of a DECLINE message. */
object DeclineReason {
    const val USER: Byte = 0
    const val BUSY: Byte = 1
    const val NO_SPACE: Byte = 2
    const val STORAGE: Byte = 3

    fun toError(reason: Byte): TransferError = when (reason) {
        BUSY -> TransferError.BUSY
        NO_SPACE -> TransferError.NO_SPACE
        STORAGE -> TransferError.STORAGE
        else -> TransferError.DECLINED
    }

    fun fromError(error: TransferError): Byte = when (error) {
        TransferError.BUSY -> BUSY
        TransferError.NO_SPACE -> NO_SPACE
        TransferError.STORAGE -> STORAGE
        else -> USER
    }
}

/** OFFER layout: u16 name length, name (UTF-8), u64 size, u16 mime length, mime (UTF-8). */
object TransferWire {
    const val MAX_NAME_BYTES = 1024
    const val MAX_MIME_BYTES = 255
    const val SHA256_BYTES = 32

    fun encodeOffer(offer: Offer): ByteArray {
        val name = offer.name.toByteArray(Charsets.UTF_8)
        val mime = offer.mime.toByteArray(Charsets.UTF_8)
        require(name.size <= MAX_NAME_BYTES && mime.size <= MAX_MIME_BYTES && offer.size >= 0) { "Invalid offer" }
        return ByteBuffer.allocate(2 + name.size + 8 + 2 + mime.size)
            .putShort(name.size.toShort()).put(name)
            .putLong(offer.size)
            .putShort(mime.size.toShort()).put(mime)
            .array()
    }

    fun decodeOffer(body: ByteArray): Offer {
        try {
            val buffer = ByteBuffer.wrap(body)
            val nameLength = buffer.short.toInt() and 0xFFFF
            if (nameLength > MAX_NAME_BYTES || buffer.remaining() < nameLength + 8 + 2) throw WireException("Bad name length")
            val name = ByteArray(nameLength).also { buffer.get(it) }
            val size = buffer.long
            if (size < 0) throw WireException("Negative size")
            val mimeLength = buffer.short.toInt() and 0xFFFF
            if (mimeLength > MAX_MIME_BYTES || buffer.remaining() != mimeLength) throw WireException("Bad mime length")
            val mime = ByteArray(mimeLength).also { buffer.get(it) }
            return Offer(String(name, Charsets.UTF_8), size, String(mime, Charsets.UTF_8))
        } catch (error: java.nio.BufferUnderflowException) {
            throw WireException("Truncated offer")
        }
    }
}
