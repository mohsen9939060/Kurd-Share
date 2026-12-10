package app.kurdshare

import android.app.Application
import app.kurdshare.core.diagnostics.CrashReporter
import app.kurdshare.core.log.AppLog

/** Process entry point: starts logging and crash recording before any screen exists. */
class KurdShareApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        CrashReporter.install(this)
        AppLog.i("App", "Started ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    }
}
