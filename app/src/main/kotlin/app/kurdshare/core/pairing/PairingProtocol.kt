package app.kurdshare.core.pairing

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException

sealed interface PairingOutcome {
    data class Success(val channel: SecureChannel) : PairingOutcome
    data class Failure(val error: LinkError) : PairingOutcome
}

/**
 * The pairing conversation over an already connected stream pair:
 * 1. both sides send HELLO (protocol version + ephemeral public key),
 * 2. both derive the short code and session keys,
 * 3. [confirm] shows the code to the user and returns their decision (it may block for a long time),
 * 4. both send an encrypted CONFIRM or REJECT; pairing succeeds only if both said CONFIRM.
 * The call blocks; run it on a background thread. Use the socket read timeout to bound the waiting.
 */
object PairingProtocol {
    const val VERSION = 1
    private const val TYPE_HELLO: Byte = 1
    const val MESSAGE_CONFIRM: Byte = 1
    const val MESSAGE_REJECT: Byte = 2
    private const val MAX_HELLO_FRAME = 4096

    fun run(
        role: LinkRole,
        input: InputStream,
        output: OutputStream,
        onClose: Closeable? = null,
        confirm: (code: String) -> Boolean,
    ): PairingOutcome {
        return try {
            val keys = HandshakeCrypto.generateKeyPair()
            val ownPublic = keys.public.encoded
            FrameIO.writeFrame(output, byteArrayOf(TYPE_HELLO, VERSION.toByte()) + ownPublic)

            val hello = FrameIO.readFrame(input, MAX_HELLO_FRAME)
            if (hello.size < 2 || hello[0] != TYPE_HELLO) return PairingOutcome.Failure(LinkError.PROTOCOL)
            if (hello[1].toInt() != VERSION) return PairingOutcome.Failure(LinkError.UNSUPPORTED_VERSION)

            val secrets = try {
                HandshakeCrypto.derive(role, keys.private, ownPublic, hello.copyOfRange(2, hello.size))
            } catch (error: GeneralSecurityException) {
                return PairingOutcome.Failure(LinkError.CRYPTO)
            }

            val accepted = confirm(secrets.code)
            val channel = SecureChannel(input, output, SecureCodec(secrets.sendKey, secrets.receiveKey), onClose)
            val sendFailed = try {
                channel.send(if (accepted) MESSAGE_CONFIRM else MESSAGE_REJECT)
                false
            } catch (error: IOException) {
                true // the peer may already have rejected and closed; its REJECT can still be waiting for us
            }
            if (!accepted) return PairingOutcome.Failure(LinkError.REJECTED_BY_ME)

            val reply = try {
                channel.receive()
            } catch (error: SecureChannelException) {
                return PairingOutcome.Failure(LinkError.CRYPTO)
            } catch (error: SocketTimeoutException) {
                return PairingOutcome.Failure(LinkError.TIMEOUT)
            } catch (error: IOException) {
                return PairingOutcome.Failure(LinkError.NETWORK)
            }
            when {
                reply.type == MESSAGE_REJECT -> PairingOutcome.Failure(LinkError.REJECTED_BY_PEER)
                sendFailed -> PairingOutcome.Failure(LinkError.NETWORK)
                reply.type == MESSAGE_CONFIRM -> PairingOutcome.Success(channel)
                else -> PairingOutcome.Failure(LinkError.PROTOCOL)
            }
        } catch (error: SocketTimeoutException) {
            PairingOutcome.Failure(LinkError.TIMEOUT)
        } catch (error: FrameException) {
            PairingOutcome.Failure(LinkError.PROTOCOL)
        } catch (error: IOException) {
            PairingOutcome.Failure(LinkError.NETWORK)
        }
    }
}
