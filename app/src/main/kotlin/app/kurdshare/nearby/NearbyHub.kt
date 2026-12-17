package app.kurdshare.nearby

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.transfer.NearbyActivity
import app.kurdshare.core.transfer.nearbyActivity
import app.kurdshare.core.wifidirect.LinkController
import app.kurdshare.data.apps.AppBundler
import app.kurdshare.core.wifidirect.WifiDirectController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Process-wide owner of everything about nearby phones (Wi-Fi Direct, the link, transfers), so a connection
 * survives the screen being closed. A foreground service with a notification keeps the process alive while
 * something is going on. Screens only look at it and call its actions.
 */
class NearbyHub(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val wifi = WifiDirectController(context)
    val link = LinkController(wifi, scope)
    val transfers = TransferCoordinator(context, link, scope)
    val installs = InstallCoordinator(context, scope)

    /** What is going on right now, as one value (drives the notification and the service). */
    val activity: StateFlow<NearbyActivity> =
        combine(link.state, transfers.state) { linkState, transferState -> nearbyActivity(linkState, transferState) }
            .stateIn(scope, SharingStarted.Eagerly, NearbyActivity.None)

    @Volatile private var discoveryVisible = false

    init {
        scope.launch(Dispatchers.IO) { AppBundler.clear(context) } // bundles left over from a previous run
        scope.launch {
            activity.map { it !is NearbyActivity.None }.distinctUntilChanged().collect { active ->
                if (active) startService() else if (!discoveryVisible) wifi.stop()
            }
        }
    }

    /**
     * The nearby-phones screen appeared or disappeared. Leaving while still setting up a connection cancels it;
     * leaving while connected keeps the connection (and its notification).
     */
    fun setDiscoveryVisible(visible: Boolean) {
        discoveryVisible = visible
        if (visible) {
            wifi.start()
            return
        }
        when (link.state.value) {
            is LinkState.Connecting, is LinkState.Securing,
            is LinkState.AwaitingConfirmation, is LinkState.WaitingForPeer -> link.disconnect()
            else -> Unit
        }
        if (activity.value is NearbyActivity.None) wifi.stop()
    }

    /** Ends the connection (button in the screen or in the notification). */
    fun disconnect() {
        link.disconnect()
        if (!discoveryVisible) wifi.stop()
    }

    private fun startService() {
        try {
            ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java))
        } catch (error: Exception) {
            // Android 12+ refuses to start it from the background; the transfer still works while the app is visible.
            AppLog.w("Nearby", "Could not start the foreground service: ${error.javaClass.simpleName}")
        }
    }
}
