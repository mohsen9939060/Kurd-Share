package app.kurdshare.core.wifidirect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.kurdshare.core.log.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Thin wrapper over WifiP2pManager for finding nearby phones.
 * Call [start] when the screen is visible and [stop] when it is not: the broadcast receiver and the
 * channel only live in between. All callbacks arrive on the main thread.
 * Device names and addresses are never written to the log (privacy).
 */
class WifiDirectController(context: Context) {
    private val appContext = context.applicationContext
    private val manager: WifiP2pManager? = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var registered = false

    /** Identifies the current channel: a late "disconnected" callback of an OLD channel must not destroy the new one. */
    private var channelGeneration = 0

    private val _state = MutableStateFlow(
        WifiDirectState(
            supported = manager != null &&
                appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT),
        ),
    )
    val state: StateFlow<WifiDirectState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val enabled = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1) ==
                        WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    AppLog.i("WifiDirect", "Wi-Fi Direct " + if (enabled) "enabled" else "disabled")
                    _state.update {
                        it.copy(
                            p2pEnabled = enabled,
                            peers = if (enabled) it.peers else emptyList(),
                            discovery = if (enabled) it.discovery else DiscoveryState.Idle,
                        )
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    AppLog.d("WifiDirect", "Connection-changed broadcast")
                    requestConnectionInfo()
                }
                WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION -> {
                    val started = intent.getIntExtra(WifiP2pManager.EXTRA_DISCOVERY_STATE, -1) ==
                        WifiP2pManager.WIFI_P2P_DISCOVERY_STARTED
                    _state.update {
                        when {
                            started -> it.copy(discovery = DiscoveryState.Discovering)
                            it.discovery is DiscoveryState.Error -> it
                            else -> it.copy(discovery = DiscoveryState.Idle)
                        }
                    }
                }
                WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        WifiP2pManager.EXTRA_WIFI_P2P_DEVICE,
                        WifiP2pDevice::class.java,
                    )
                    _state.update { it.copy(thisDeviceName = device?.deviceName?.ifBlank { null }) }
                }
            }
        }
    }

    /** Opens the channel and starts listening for system events. Safe to call twice. */
    fun start() {
        val m = manager ?: return
        if (registered || !_state.value.supported) return
        val generation = ++channelGeneration
        channel = m.initialize(appContext, Looper.getMainLooper()) {
            if (generation == channelGeneration) {
                AppLog.w("WifiDirect", "Wi-Fi Direct channel was disconnected by the system")
                channel = null
                _state.update { it.copy(discovery = DiscoveryState.Idle, peers = emptyList()) }
            } else {
                AppLog.d("WifiDirect", "An old channel finished closing")
            }
        }
        if (channel == null) {
            AppLog.w("WifiDirect", "initialize() returned no channel: treating as unsupported")
            _state.update { it.copy(supported = false) }
            return
        }
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
        // The system also sends the state later; Wi-Fi on/off is a good first guess until then.
        val wifiOn = (appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.isWifiEnabled
        _state.update { if (it.p2pEnabled == null) it.copy(p2pEnabled = wifiOn) else it }
        AppLog.i("WifiDirect", "Controller started")
    }

    /** Stops searching, stops listening and closes the channel. Safe to call twice. */
    fun stop() {
        if (!registered) return
        try {
            appContext.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered.
        }
        registered = false
        channelGeneration++ // callbacks of the channel we are about to close are now ignored
        val m = manager
        val ch = channel
        if (m != null && ch != null) {
            try {
                m.stopPeerDiscovery(ch, null)
            } catch (_: SecurityException) {
                // Permission was revoked meanwhile: nothing to stop.
            }
            if (Build.VERSION.SDK_INT >= 27) ch.close()
        }
        channel = null
        _state.update { it.copy(discovery = DiscoveryState.Idle, peers = emptyList(), connection = P2pConnection()) }
        AppLog.i("WifiDirect", "Controller stopped")
    }

    /** (Re)starts the search. Stops a running search first, which avoids the common "busy" error. */
    fun startDiscovery() {
        val m = manager
        val ch = channel
        if (m == null || ch == null) {
            AppLog.w("WifiDirect", "startDiscovery ignored: controller is not started")
            return
        }
        try {
            m.stopPeerDiscovery(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = discover()
                    override fun onFailure(reason: Int) = discover()
                },
            )
        } catch (error: SecurityException) {
            fail(DiscoveryError.PERMISSION, error)
        }
    }

    fun stopDiscovery() {
        val m = manager
        val ch = channel ?: return
        try {
            m?.stopPeerDiscovery(ch, null)
        } catch (_: SecurityException) {
            // Nothing to stop without the permission.
        }
        _state.update { it.copy(discovery = DiscoveryState.Idle) }
    }


    /** Asks the other phone to join a group with this one. [onResult] gets null when the request was sent. */
    fun connect(address: String, onResult: (DiscoveryError?) -> Unit) {
        val m = manager
        val ch = channel
        if (m == null || ch == null) {
            onResult(DiscoveryError.FAILED)
            return
        }
        val config = WifiP2pConfig().apply {
            deviceAddress = address
            wps.setup = WpsInfo.PBC // push-button: the other phone confirms with its own system dialog
        }
        try {
            m.connect(
                ch,
                config,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        AppLog.i("WifiDirect", "Connection request sent")
                        onResult(null)
                    }

                    override fun onFailure(reason: Int) {
                        AppLog.w("WifiDirect", "Connection request failed: code=$reason")
                        onResult(DiscoveryError.fromCode(reason))
                    }
                },
            )
        } catch (error: SecurityException) {
            AppLog.w("WifiDirect", "connect blocked", error)
            onResult(DiscoveryError.PERMISSION)
        }
    }

    /** Cancels a connection request that has not formed a group yet. */
    fun cancelConnect() {
        val m = manager
        val ch = channel ?: return
        try {
            m?.cancelConnect(ch, null)
        } catch (_: SecurityException) {
            // Nothing to cancel without the permission.
        }
    }

    /** Leaves and removes the current group (disconnects from the other phone). */
    fun removeGroup() {
        val m = manager
        val ch = channel ?: return
        try {
            m?.removeGroup(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = AppLog.i("WifiDirect", "Group removed")
                    override fun onFailure(reason: Int) = AppLog.d("WifiDirect", "removeGroup: code=$reason (no group?)")
                },
            )
        } catch (_: SecurityException) {
            // Nothing to remove without the permission.
        }
    }

    private fun requestConnectionInfo() {
        val m = manager
        val ch = channel
        if (m == null || ch == null) return
        try {
            m.requestConnectionInfo(ch) { info ->
                if (info != null && info.groupFormed) {
                    AppLog.i("WifiDirect", "Group formed (owner=${info.isGroupOwner})")
                    _state.update {
                        it.copy(
                            connection = P2pConnection(
                                groupFormed = true,
                                isGroupOwner = info.isGroupOwner,
                                ownerAddress = info.groupOwnerAddress?.hostAddress,
                                peerName = it.connection.peerName,
                            ),
                        )
                    }
                    requestGroupInfo()
                } else {
                    if (_state.value.connection.groupFormed) AppLog.i("WifiDirect", "Group gone")
                    _state.update { it.copy(connection = P2pConnection()) }
                }
            }
        } catch (error: SecurityException) {
            AppLog.w("WifiDirect", "requestConnectionInfo blocked", error)
        }
    }

    /** Finds the name of the other phone in the group (the owner, or the first client). */
    private fun requestGroupInfo() {
        val m = manager
        val ch = channel
        if (m == null || ch == null) return
        try {
            m.requestGroupInfo(ch) { group ->
                val other = when {
                    group == null -> null
                    group.isGroupOwner -> group.clientList.firstOrNull()
                    else -> group.owner
                }
                val name = other?.deviceName?.ifBlank { null }
                _state.update { it.copy(connection = it.connection.copy(peerName = name ?: it.connection.peerName)) }
            }
        } catch (_: SecurityException) {
            // The name is optional.
        }
    }

    private fun discover() {
        val m = manager
        val ch = channel
        if (m == null || ch == null) return
        AppLog.i("WifiDirect", "Discovery requested")
        try {
            m.discoverPeers(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        AppLog.i("WifiDirect", "Discovery started")
                        _state.update { it.copy(discovery = DiscoveryState.Discovering) }
                        refreshDeviceInfo()
                    }

                    override fun onFailure(reason: Int) {
                        val error = DiscoveryError.fromCode(reason)
                        AppLog.w("WifiDirect", "Discovery failed: code=$reason ($error)")
                        _state.update { it.copy(discovery = DiscoveryState.Error(error)) }
                    }
                },
            )
        } catch (error: SecurityException) {
            fail(DiscoveryError.PERMISSION, error)
        }
    }

    private fun fail(error: DiscoveryError, cause: Throwable) {
        AppLog.w("WifiDirect", "Discovery blocked: $error", cause)
        _state.update { it.copy(discovery = DiscoveryState.Error(error)) }
    }

    private fun requestPeers() {
        val m = manager
        val ch = channel
        if (m == null || ch == null) return
        try {
            m.requestPeers(ch) { list ->
                val peers = PeerMapper.map(
                    list.deviceList.map { RawPeer(it.deviceName, it.deviceAddress, it.status) },
                )
                val byStatus = peers.groupingBy { it.status }.eachCount().entries.joinToString { "${it.key}=${it.value}" }
                AppLog.i("WifiDirect", "Peers updated: ${peers.size} ($byStatus)") // statuses only, never names or addresses
                _state.update { it.copy(peers = peers) }
            }
        } catch (error: SecurityException) {
            AppLog.w("WifiDirect", "requestPeers blocked", error)
        }
    }

    /** This phone's own Wi-Fi Direct name (Android 10+ can ask; older versions send it as a broadcast). */
    private fun refreshDeviceInfo() {
        if (Build.VERSION.SDK_INT < 29) return
        val m = manager
        val ch = channel
        if (m == null || ch == null) return
        try {
            m.requestDeviceInfo(ch) { device ->
                _state.update { it.copy(thisDeviceName = device?.deviceName?.ifBlank { null }) }
            }
        } catch (_: SecurityException) {
            // Optional information: ignore.
        }
    }
}
