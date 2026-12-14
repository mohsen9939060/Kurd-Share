package app.kurdshare.core.wifidirect

import app.kurdshare.core.log.AppLog
import app.kurdshare.core.pairing.LinkError
import app.kurdshare.core.pairing.LinkRole
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.pairing.PairingOutcome
import app.kurdshare.core.pairing.PairingProtocol
import app.kurdshare.core.pairing.SecureChannel
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Maps a Wi-Fi Direct connection request failure to a [LinkError]. */
fun DiscoveryError.toLinkError(): LinkError = when (this) {
    DiscoveryError.BUSY -> LinkError.BUSY
    DiscoveryError.UNSUPPORTED -> LinkError.UNSUPPORTED
    DiscoveryError.PERMISSION -> LinkError.PERMISSION
    DiscoveryError.FAILED -> LinkError.CONNECT_FAILED
}

/**
 * Runs one connection from tap to "securely connected":
 * 1. Wi-Fi Direct group (the other phone accepts the system invitation),
 * 2. TCP between the two phones (the group owner listens, the other phone connects),
 * 3. key exchange and the 4-digit code both users must confirm ([PairingProtocol]).
 * Both phones run the same code: the one that did not tap "Connect" simply starts at step 2 when the group forms.
 * Names, addresses and codes are never logged.
 */
class LinkController(
    private val p2p: WifiDirectController,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<LinkState>(LinkState.Idle)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    /** The encrypted channel while [LinkState.Connected]; file transfer (a later step) will use it. */
    @Volatile
    var channel: SecureChannel? = null
        private set

    private val lock = Any()
    private var attempt = 0
    private var decision: CompletableDeferred<Boolean>? = null
    private var handshakeJob: Job? = null
    private var timeoutJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var socket: Socket? = null
    private var peerNameHint = ""
    private var waitForGroupGone = false

    init {
        scope.launch {
            p2p.state.map { it.connection }.distinctUntilChanged().collect { onConnectionChanged(it) }
        }
    }

    /** The user tapped "Connect" on a phone in the list. */
    fun connect(peer: PeerDevice) {
        val id: Int
        synchronized(lock) {
            val current = _state.value
            if (current !is LinkState.Idle && current !is LinkState.Failed) return
            id = ++attempt
            peerNameHint = peer.name
            waitForGroupGone = false
            _state.value = LinkState.Connecting(peer.name)
        }
        AppLog.i("Link", "Connect requested")
        // Do NOT stop the search first: stopping it empties Android's list of peers and connect() then fails at once
        // with ERROR (seen on real phones). Android stops the search itself when the connection starts.
        requestConnection(id, peer.address, attemptsLeft = 2)
        timeoutJob = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            synchronized(lock) { if (attempt != id || _state.value !is LinkState.Connecting) return@launch }
            fail(id, LinkError.TIMEOUT)
        }
    }

    private fun requestConnection(id: Int, address: String, attemptsLeft: Int) {
        p2p.connect(address) { error ->
            if (error == null) return@connect
            val transient = error == DiscoveryError.FAILED || error == DiscoveryError.BUSY
            if (transient && attemptsLeft > 1) {
                AppLog.w("Link", "Connect request failed ($error), trying once more")
                scope.launch {
                    delay(RETRY_DELAY_MS)
                    val stillConnecting = synchronized(lock) { attempt == id && _state.value is LinkState.Connecting }
                    if (stillConnecting) requestConnection(id, address, attemptsLeft - 1)
                }
            } else {
                fail(id, error.toLinkError())
            }
        }
    }

    /** The user decided whether the code on the other phone is the same. */
    fun confirmCode(matches: Boolean) {
        synchronized(lock) { decision }?.complete(matches)
    }

    /** Ends everything (cancel, disconnect, or screen closed). Does nothing when nothing is going on. */
    fun disconnect() {
        synchronized(lock) {
            val groupExists = p2p.state.value.connection.groupFormed
            if (_state.value is LinkState.Idle && !groupExists) return
            attempt++ // invalidates every running job
            teardownLocked()
            waitForGroupGone = groupExists
            _state.value = LinkState.Idle
        }
        AppLog.i("Link", "Disconnected by the user")
    }

    /** Leaves the error screen. */
    fun dismiss() {
        synchronized(lock) { if (_state.value is LinkState.Failed) _state.value = LinkState.Idle }
    }

    private fun onConnectionChanged(connection: P2pConnection) {
        synchronized(lock) {
            if (!connection.groupFormed) waitForGroupGone = false
            val current = _state.value
            if (connection.groupFormed) {
                if (waitForGroupGone) return // the group we just removed is still shutting down
                if (handshakeJob == null && (current is LinkState.Idle || current is LinkState.Connecting)) {
                    startHandshakeLocked(connection)
                }
            } else if (
                current is LinkState.Securing || current is LinkState.AwaitingConfirmation ||
                current is LinkState.WaitingForPeer || current is LinkState.Connected
            ) {
                AppLog.w("Link", "Wi-Fi Direct group disappeared")
                failLocked(LinkError.DISCONNECTED)
            }
        }
    }

    private fun startHandshakeLocked(connection: P2pConnection) {
        val id = ++attempt
        timeoutJob?.cancel()
        timeoutJob = null
        _state.value = LinkState.Securing(displayName())
        handshakeJob = scope.launch(Dispatchers.IO) { runHandshake(id, connection) }
    }

    private suspend fun runHandshake(id: Int, connection: P2pConnection) {
        val role = if (connection.isGroupOwner) LinkRole.SERVER else LinkRole.CLIENT
        AppLog.i("Link", "Key exchange started as $role")
        try {
            val peerSocket = if (role == LinkRole.SERVER) acceptClient(id) else connectToOwner(connection.ownerAddress)
            peerSocket.soTimeout = READ_TIMEOUT_MS
            peerSocket.tcpNoDelay = true
            synchronized(lock) {
                if (id != attempt) {
                    peerSocket.close()
                    return
                }
                socket = peerSocket
            }
            val outcome = PairingProtocol.run(
                role = role,
                input = peerSocket.getInputStream(),
                output = peerSocket.getOutputStream(),
                onClose = peerSocket,
            ) { code -> askUser(id, code) }
            when (outcome) {
                is PairingOutcome.Success -> {
                    // Idle time between transfers is normal: no read timeout from now on, but detect dead peers.
                    peerSocket.soTimeout = 0
                    peerSocket.keepAlive = true
                    synchronized(lock) {
                        if (id == attempt) {
                            channel = outcome.channel
                            _state.value = LinkState.Connected(displayName())
                            AppLog.i("Link", "Securely connected")
                        } else {
                            outcome.channel.close()
                        }
                    }
                }
                is PairingOutcome.Failure -> {
                    // Let the other phone read our "reject" before the socket closes.
                    if (outcome.error == LinkError.REJECTED_BY_ME) delay(CLOSE_GRACE_MS)
                    fail(id, outcome.error)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: SocketTimeoutException) {
            fail(id, LinkError.TIMEOUT)
        } catch (error: IOException) {
            AppLog.w("Link", "Socket problem: ${error.javaClass.simpleName}") // no stack trace: it can contain the peer address
            fail(id, LinkError.NETWORK)
        }
    }

    private fun acceptClient(id: Int): Socket {
        val server = ServerSocket()
        server.reuseAddress = true
        server.bind(InetSocketAddress(PORT))
        server.soTimeout = ACCEPT_TIMEOUT_MS
        synchronized(lock) {
            if (id != attempt) {
                server.close()
                throw IOException("Attempt cancelled")
            }
            serverSocket = server
        }
        try {
            return server.accept()
        } finally {
            server.close()
        }
    }

    private suspend fun connectToOwner(host: String?): Socket {
        if (host == null) throw IOException("No group owner address")
        val deadline = System.nanoTime() + CLIENT_CONNECT_TOTAL_MS * 1_000_000L
        while (true) {
            val candidate = Socket()
            try {
                candidate.connect(InetSocketAddress(host, PORT), CLIENT_CONNECT_ATTEMPT_MS)
                return candidate
            } catch (error: IOException) {
                candidate.close()
                // The group owner may not be listening yet: try again until the deadline.
                if (System.nanoTime() >= deadline) throw SocketTimeoutException("Group owner not reachable")
                delay(CLIENT_RETRY_DELAY_MS)
            }
        }
    }

    /** Called from the protocol thread: shows the code and waits (blocking) for the user's answer. */
    private fun askUser(id: Int, code: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        synchronized(lock) {
            if (id != attempt) return false
            decision = answer
            _state.value = LinkState.AwaitingConfirmation(displayName(), code)
        }
        AppLog.i("Link", "Code shown to the user")
        val accepted = runBlocking { withTimeoutOrNull(DECISION_TIMEOUT_MS) { answer.await() } } ?: false
        synchronized(lock) {
            if (id != attempt) return false
            if (accepted) _state.value = LinkState.WaitingForPeer(displayName())
        }
        AppLog.i("Link", if (accepted) "User said the codes match" else "User rejected the code (or did not answer)")
        return accepted
    }

    private fun fail(id: Int, error: LinkError) {
        synchronized(lock) {
            if (id != attempt) return // an older attempt: ignore
            failLocked(error)
        }
    }

    private fun failLocked(error: LinkError) {
        AppLog.w("Link", "Connection failed: $error")
        val groupExists = p2p.state.value.connection.groupFormed
        attempt++
        teardownLocked()
        waitForGroupGone = groupExists
        _state.value = LinkState.Failed(error)
    }

    /** Stops jobs, closes sockets and leaves the Wi-Fi Direct group. Caller holds [lock]. */
    private fun teardownLocked() {
        timeoutJob?.cancel()
        timeoutJob = null
        decision?.complete(false)
        decision = null
        handshakeJob?.cancel()
        handshakeJob = null
        closeQuietly(serverSocket)
        closeQuietly(socket)
        serverSocket = null
        socket = null
        channel = null
        p2p.cancelConnect()
        p2p.removeGroup()
    }

    private fun closeQuietly(socket: java.io.Closeable?) {
        try {
            socket?.close()
        } catch (_: IOException) {
            // Already closed.
        }
    }

    /** The other phone's name, or "" when unknown. */
    private fun displayName(): String = peerNameHint.ifEmpty { p2p.state.value.connection.peerName.orEmpty() }

    private companion object {
        const val PORT = 47615
        const val CONNECT_TIMEOUT_MS = 45_000L
        const val ACCEPT_TIMEOUT_MS = 45_000
        const val CLIENT_CONNECT_TOTAL_MS = 30_000L
        const val CLIENT_CONNECT_ATTEMPT_MS = 3_000
        const val CLIENT_RETRY_DELAY_MS = 1_000L
        const val DECISION_TIMEOUT_MS = 60_000L
        const val READ_TIMEOUT_MS = 90_000
        const val CLOSE_GRACE_MS = 300L
        const val RETRY_DELAY_MS = 800L
    }
}
