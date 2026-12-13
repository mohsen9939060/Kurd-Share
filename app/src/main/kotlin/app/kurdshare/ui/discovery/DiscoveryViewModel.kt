package app.kurdshare.ui.discovery

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import app.kurdshare.KurdShareApplication
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.transfer.TransferState
import app.kurdshare.core.wifidirect.PeerDevice
import app.kurdshare.core.wifidirect.WifiDirectState
import app.kurdshare.nearby.NearbyHub
import kotlinx.coroutines.flow.StateFlow

/** Thin view of [NearbyHub] for the nearby-phones screen. The real work lives in the hub, which outlives the screen. */
class DiscoveryViewModel(private val hub: NearbyHub) : ViewModel() {
    val state: StateFlow<WifiDirectState> = hub.wifi.state
    val linkState: StateFlow<LinkState> = hub.link.state
    val transferState: StateFlow<TransferState> = hub.transfers.state

    fun onScreenStarted() = hub.setDiscoveryVisible(true)
    fun onScreenStopped() = hub.setDiscoveryVisible(false)

    fun startDiscovery() = hub.wifi.startDiscovery()
    fun stopDiscovery() = hub.wifi.stopDiscovery()

    fun connectTo(peer: PeerDevice) = hub.link.connect(peer)
    fun confirmCode(matches: Boolean) = hub.link.confirmCode(matches)
    fun disconnect() = hub.disconnect()
    fun dismissLinkError() = hub.link.dismiss()

    fun sendFile(uri: Uri) = hub.transfers.sendFile(uri)
    fun acceptIncoming() = hub.transfers.acceptIncoming()
    fun declineIncoming() = hub.transfers.declineIncoming()
    fun cancelTransfer() = hub.transfers.cancel()
    fun acknowledgeTransfer() = hub.transfers.acknowledge()

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DiscoveryViewModel((context.applicationContext as KurdShareApplication).hub) as T
    }
}
