package app.kurdshare.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import app.kurdshare.KurdShareApplication
import app.kurdshare.core.appbundle.InstallFailure
import app.kurdshare.core.appbundle.InstallStatus
import app.kurdshare.core.log.AppLog

/** Receives the PackageInstaller result: shows Android's confirmation screen, then reports done or failed. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val installs = (context.applicationContext as KurdShareApplication).hub.installs
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, InstallStatus.FAILURE)
        AppLog.i("Apps", "Install status: $status")
        when (status) {
            InstallStatus.PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    installs.onFailure(InstallFailure.OTHER)
                    return
                }
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    installs.onWaitingForUser()
                } catch (error: Exception) {
                    AppLog.w("Apps", "Could not open the install confirmation: ${error.javaClass.simpleName}")
                    installs.onFailure(InstallFailure.BLOCKED)
                }
            }
            InstallStatus.SUCCESS -> installs.onSuccess()
            else -> installs.onFailure(InstallFailure.fromStatus(status))
        }
    }

    companion object {
        const val ACTION = "app.kurdshare.action.INSTALL_RESULT"
    }
}
