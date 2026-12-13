package app.kurdshare.nearby

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kurdshare.MainActivity
import app.kurdshare.R
import app.kurdshare.core.transfer.NearbyActivity

/** Builds the ongoing notification shown while the foreground service runs. */
object TransferNotification {
    const val CHANNEL_ID = "transfer"
    const val NOTIFICATION_ID = 7

    fun ensureChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.notif_channel_name))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun build(context: Context, activity: NearbyActivity): Notification {
        fun peer(name: String) = name.ifEmpty { context.getString(R.string.link_unknown_peer) }
        var percent: Int? = null
        val text = when (activity) {
            is NearbyActivity.Linking -> context.getString(R.string.notif_linking, peer(activity.peerName))
            is NearbyActivity.Connected -> context.getString(R.string.notif_connected, peer(activity.peerName))
            is NearbyActivity.Sending -> {
                percent = activity.percent
                context.getString(R.string.notif_sending, activity.fileName)
            }
            is NearbyActivity.Receiving -> {
                percent = activity.percent
                context.getString(R.string.notif_receiving, activity.fileName)
            }
            is NearbyActivity.Incoming -> context.getString(R.string.notif_incoming, peer(activity.peerName), activity.fileName)
            NearbyActivity.None -> context.getString(R.string.app_name)
        }

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val disconnect = PendingIntent.getService(
            context,
            1,
            Intent(context, TransferService::class.java).setAction(TransferService.ACTION_DISCONNECT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openApp)
            .addAction(0, context.getString(R.string.notif_disconnect), disconnect)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { percent?.let { setProgress(100, it, false) } }
            .build()
    }
}
