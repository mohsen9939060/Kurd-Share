package app.kurdshare.ui.discovery

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import app.kurdshare.core.wifidirect.WifiDirectController
import app.kurdshare.core.wifidirect.WifiDirectState
import kotlinx.coroutines.flow.StateFlow

/** Connects the discovery screen to the Wi-Fi Direct layer. The controller only runs while the screen is visible. */
class DiscoveryViewModel(private val controller: WifiDirectController) : ViewModel() {
    val state: StateFlow<WifiDirectState> = controller.state

    fun onScreenStarted() = controller.start()
    fun onScreenStopped() = controller.stop()
    fun startDiscovery() = controller.startDiscovery()
    fun stopDiscovery() = controller.stopDiscovery()

    override fun onCleared() {
        controller.stop()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DiscoveryViewModel(WifiDirectController(context.applicationContext)) as T
    }
}
