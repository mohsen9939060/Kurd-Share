package app.kurdshare.core.pairing

import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the real pairing conversation between two threads over real loopback TCP sockets. */
class PairingProtocolTest {
    private class Sockets(val client: Socket, val server: Socket) : Closeable {
        override fun close() {
            client.close()
            server.close()
        }
    }

    private fun connectedSockets(timeoutMillis: Int = 10_000): Sockets {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { listener ->
            val client = Socket(InetAddress.getLoopbackAddress(), listener.localPort)
            val server = listener.accept()
            client.soTimeout = timeoutMillis
            server.soTimeout = timeoutMillis
            return Sockets(client, server)
        }
    }

    private class Result(val client: PairingOutcome, val server: PairingOutcome, val clientCode: String?, val serverCode: String?)

    private fun runBoth(
        sockets: Sockets,
        clientAccepts: Boolean = true,
        serverAccepts: Boolean = true,
    ): Result {
        var clientCode: String? = null
        var serverCode: String? = null
        val pool = Executors.newFixedThreadPool(2)
        try {
            val client = pool.submit(Callable {
                PairingProtocol.run(LinkRole.CLIENT, sockets.client.getInputStream(), sockets.client.getOutputStream()) {
                    clientCode = it
                    clientAccepts
                }
            })
            val server = pool.submit(Callable {
                PairingProtocol.run(LinkRole.SERVER, sockets.server.getInputStream(), sockets.server.getOutputStream()) {
                    serverCode = it
                    serverAccepts
                }
            })
            return Result(client.get(30, TimeUnit.SECONDS), server.get(30, TimeUnit.SECONDS), clientCode, serverCode)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun failureOf(outcome: PairingOutcome): LinkError {
        assertTrue("Expected a failure but got $outcome", outcome is PairingOutcome.Failure)
        return (outcome as PairingOutcome.Failure).error
    }

    @Test
    fun bothConfirmThenEncryptedDataFlowsBothWays() {
        connectedSockets().use { sockets ->
            val result = runBoth(sockets)
            assertEquals("both phones must show the same code", result.clientCode, result.serverCode)
            assertTrue(Regex("\\d{4}").matches(result.clientCode!!))
            val clientChannel = (result.client as PairingOutcome.Success).channel
            val serverChannel = (result.server as PairingOutcome.Success).channel

            clientChannel.send(10, "ping".toByteArray())
            val received = serverChannel.receive()
            assertEquals(10.toByte(), received.type)
            assertArrayEquals("ping".toByteArray(), received.body)

            val big = ByteArray(700_000) { (it * 31).toByte() }
            serverChannel.send(11, big)
            val bigReceived = clientChannel.receive()
            assertEquals(11.toByte(), bigReceived.type)
            assertArrayEquals(big, bigReceived.body)
        }
    }

    @Test
    fun clientRejects() {
        connectedSockets().use { sockets ->
            val result = runBoth(sockets, clientAccepts = false)
            assertEquals(LinkError.REJECTED_BY_ME, failureOf(result.client))
            assertEquals(LinkError.REJECTED_BY_PEER, failureOf(result.server))
        }
    }

    @Test
    fun serverRejects() {
        connectedSockets().use { sockets ->
            val result = runBoth(sockets, serverAccepts = false)
            assertEquals(LinkError.REJECTED_BY_PEER, failureOf(result.client))
            assertEquals(LinkError.REJECTED_BY_ME, failureOf(result.server))
        }
    }

    @Test
    fun bothReject() {
        connectedSockets().use { sockets ->
            val result = runBoth(sockets, clientAccepts = false, serverAccepts = false)
            assertEquals(LinkError.REJECTED_BY_ME, failureOf(result.client))
            assertEquals(LinkError.REJECTED_BY_ME, failureOf(result.server))
        }
    }

    /** Runs only the server side against a hand-made peer that writes raw bytes. */
    private fun serverAgainst(peer: (Socket) -> Unit, timeoutMillis: Int = 10_000): LinkError {
        connectedSockets(timeoutMillis).use { sockets ->
            val pool = Executors.newSingleThreadExecutor()
            try {
                val outcome = pool.submit(Callable {
                    PairingProtocol.run(LinkRole.SERVER, sockets.server.getInputStream(), sockets.server.getOutputStream()) { true }
                })
                peer(sockets.client)
                return failureOf(outcome.get(30, TimeUnit.SECONDS))
            } finally {
                pool.shutdownNow()
            }
        }
    }

    private fun hello(version: Int, key: ByteArray): ByteArray = byteArrayOf(1, version.toByte()) + key

    @Test
    fun newerProtocolVersionIsReported() {
        val error = serverAgainst({ FrameIO.writeFrame(it.getOutputStream(), hello(9, HandshakeCrypto.generateKeyPair().public.encoded)) })
        assertEquals(LinkError.UNSUPPORTED_VERSION, error)
    }

    @Test
    fun wrongFirstMessageIsAProtocolError() {
        val error = serverAgainst({ FrameIO.writeFrame(it.getOutputStream(), byteArrayOf(7, 1, 2, 3)) })
        assertEquals(LinkError.PROTOCOL, error)
    }

    @Test
    fun hugeFrameIsAProtocolError() {
        val error = serverAgainst({ it.getOutputStream().apply { write(byteArrayOf(0, 1, 0, 0)); flush() } })
        assertEquals(LinkError.PROTOCOL, error)
    }

    @Test
    fun garbageKeyIsACryptoError() {
        val error = serverAgainst({ FrameIO.writeFrame(it.getOutputStream(), hello(1, ByteArray(91) { 5 })) })
        assertEquals(LinkError.CRYPTO, error)
    }

    @Test
    fun peerThatHangsUpIsANetworkError() {
        val error = serverAgainst({ it.close() })
        assertEquals(LinkError.NETWORK, error)
    }

    @Test
    fun silentPeerTimesOut() {
        val error = serverAgainst({ /* never writes anything */ }, timeoutMillis = 400)
        assertEquals(LinkError.TIMEOUT, error)
    }
}
