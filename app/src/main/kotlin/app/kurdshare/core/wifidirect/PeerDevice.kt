package app.kurdshare.core.wifidirect

import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager

/** Connection status of a nearby device, from WifiP2pDevice.status. */
enum class PeerStatus {
    AVAILABLE, CONNECTED, INVITED, UNAVAILABLE, FAILED;

    companion object {
        fun fromCode(code: Int): PeerStatus = when (code) {
            WifiP2pDevice.AVAILABLE -> AVAILABLE
            WifiP2pDevice.CONNECTED -> CONNECTED
            WifiP2pDevice.INVITED -> INVITED
            WifiP2pDevice.FAILED -> FAILED
            else -> UNAVAILABLE
        }
    }
}

/** A phone found nearby. [name] may be empty (the UI then shows a placeholder). The address is for step 6 only. */
data class PeerDevice(val name: String, val address: String, val status: PeerStatus)

/** Raw values copied from the system list, so the mapping below can be unit-tested. */
data class RawPeer(val name: String?, val address: String?, val statusCode: Int)

object PeerMapper {
    /** Drops entries without an address, removes duplicates, and sorts: available first, then by name. */
    fun map(raw: List<RawPeer>): List<PeerDevice> =
        raw.mapNotNull { item ->
            val address = item.address?.trim().orEmpty()
            if (address.isEmpty()) null else PeerDevice(item.name?.trim().orEmpty(), address, PeerStatus.fromCode(item.statusCode))
        }
            .distinctBy { it.address }
            .sortedWith(compareBy<PeerDevice> { it.status.ordinal }.thenBy { it.name.lowercase() })
}

/** Why starting a search failed. */
enum class DiscoveryError {
    BUSY, UNSUPPORTED, FAILED, PERMISSION;

    companion object {
        /** Maps WifiP2pManager failure codes. Unknown codes are a generic failure. */
        fun fromCode(code: Int): DiscoveryError = when (code) {
            WifiP2pManager.BUSY -> BUSY
            WifiP2pManager.P2P_UNSUPPORTED -> UNSUPPORTED
            else -> FAILED
        }
    }
}

sealed interface DiscoveryState {
    data object Idle : DiscoveryState
    data object Discovering : DiscoveryState
    data class Error(val error: DiscoveryError) : DiscoveryState
}

/** The Wi-Fi Direct group, once two phones are connected. [peerName] is the other phone's name when known. */
data class P2pConnection(
    val groupFormed: Boolean = false,
    val isGroupOwner: Boolean = false,
    val ownerAddress: String? = null,
    val peerName: String? = null,
)

/** Everything the discovery screen needs from the Wi-Fi Direct layer. */
data class WifiDirectState(
    val supported: Boolean,
    /** Null until the system reports the Wi-Fi Direct state. */
    val p2pEnabled: Boolean? = null,
    val thisDeviceName: String? = null,
    val peers: List<PeerDevice> = emptyList(),
    val discovery: DiscoveryState = DiscoveryState.Idle,
    val connection: P2pConnection = P2pConnection(),
)
