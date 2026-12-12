package app.kurdshare.ui.discovery

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.wifidirect.LinkController
import app.kurdshare.core.wifidirect.PeerDevice
import app.kurdshare.core.wifidirect.WifiDirectController
import app.kurdshare.core.wifidirect.WifiDirectState
import kotlinx.coroutines.flow.StateFlow

/**
 * Connects the nearby-phones screen to the Wi-Fi Direct layer and the pairing flow.
 * Everything runs only while the screen is visible: leaving it ends the connection (a background
 * service for long transfers comes with file transfer in a later step).
 */
class DiscoveryViewModel(private val controller: WifiDirectController) : ViewModel() {
    private val link = LinkController(controller, viewModelScope)

    val state: StateFlow<WifiDirectState> = controller.state
    val linkState: StateFlow<LinkState> = link.state

    fun onScreenStarted() = controller.start()

    fun onScreenStopped() {
        link.disconnect()
        controller.stop()
    }

    fun startDiscovery() = controller.startDiscovery()
    fun stopDiscovery() = controller.stopDiscovery()

    fun connectTo(peer: PeerDevice) = link.connect(peer)
    fun confirmCode(matches: Boolean) = link.confirmCode(matches)
    fun disconnect() = link.disconnect()
    fun dismissLinkError() = link.dismiss()

    override fun onCleared() {
        link.disconnect()
        controller.stop()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DiscoveryViewModel(WifiDirectController(context.applicationContext)) as T
    }
}
