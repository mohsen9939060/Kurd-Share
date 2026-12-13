package app.kurdshare.nearby

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import app.kurdshare.KurdShareApplication
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.transfer.NearbyActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Foreground service: keeps the process (and so the connection and the running transfer) alive while the
 * screen is off or the app is in the background. It stops itself when nothing is going on.
 */
class TransferService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val hub = (application as KurdShareApplication).hub
        if (intent?.action == ACTION_DISCONNECT) {
            AppLog.i("Service", "Disconnect pressed in the notification")
            hub.disconnect()
        }
        TransferNotification.ensureChannel(this)
        val first = hub.activity.value.takeIf { it !is NearbyActivity.None } ?: NearbyActivity.Linking("")
        try {
            // Must be called within seconds of startForegroundService.
            ServiceCompat.startForeground(
                this,
                TransferNotification.NOTIFICATION_ID,
                TransferNotification.build(this, first),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } catch (error: Exception) {
            AppLog.w("Service", "startForeground failed: ${error.javaClass.simpleName}")
            stopSelf()
            return START_NOT_STICKY
        }
        watcher?.cancel()
        watcher = scope.launch {
            hub.activity.collect { activity ->
                if (activity is NearbyActivity.None) {
                    stopSelf()
                } else {
                    try {
                        NotificationManagerCompat.from(this@TransferService)
                            .notify(TransferNotification.NOTIFICATION_ID, TransferNotification.build(this@TransferService, activity))
                    } catch (_: SecurityException) {
                        // Notifications are not allowed: the service still runs.
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_DISCONNECT = "app.kurdshare.action.DISCONNECT"
    }
}
