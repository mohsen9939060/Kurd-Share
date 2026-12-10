package app.kurdshare.core.diagnostics

import android.content.Context
import app.kurdshare.core.log.AppLog
import java.io.File
import java.io.IOException

/**
 * Saves a crash report (and a log line) when an uncaught exception kills the app,
 * then lets Android handle the crash as usual. Everything stays on the device.
 */
object CrashReporter {
    @Volatile private var store: CrashStore? = null

    fun install(context: Context) {
        store = CrashStore(File(context.applicationContext.filesDir, "crash"))
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                AppLog.e("Crash", "Uncaught exception in ${thread.name}", error)
                AppLog.flush(1000)
                store?.save(CrashReportFormatter.format(System.currentTimeMillis(), thread.name, error))
            } catch (_: Throwable) {
                // The crash handler itself must never throw.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The last crash report, or null. Call from a background thread. */
    @Throws(IOException::class)
    fun lastCrash(): String? = store?.read()

    fun clear() {
        store?.clear()
    }
}
