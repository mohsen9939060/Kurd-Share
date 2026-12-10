package app.kurdshare.core.log

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * App-wide logger. Lines go to logcat and to a rotating file in the app's private storage
 * (never to the network). The file is written on a background thread.
 * Do not log personal data: the log is meant to be copied and sent to the developer.
 */
object AppLog {
    @Volatile private var store: LogFileStore? = null
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "AppLog").apply { isDaemon = true }
    }

    fun init(context: Context) {
        store = LogFileStore(File(context.applicationContext.filesDir, "logs"))
    }

    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message, null)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message, null)
    fun w(tag: String, message: String, error: Throwable? = null) = log(LogLevel.WARN, tag, message, error)
    fun e(tag: String, message: String, error: Throwable? = null) = log(LogLevel.ERROR, tag, message, error)

    private fun log(level: LogLevel, tag: String, message: String, error: Throwable?) {
        val full = if (error == null) message else message + "\n" + LogFormatter.stackTrace(error)
        Log.println(level.priority, tag, full)
        val line = LogFormatter.format(LogEntry(System.currentTimeMillis(), level, tag, full))
        executor.execute {
            try {
                store?.append(line)
            } catch (_: IOException) {
                // Logging must never crash the app.
            }
        }
    }

    /** Last [maxLines] lines from disk. Call from a background thread. */
    @Throws(IOException::class)
    fun readTail(maxLines: Int): List<String> = store?.readTail(maxLines) ?: emptyList()

    fun clear() {
        store?.clear()
    }

    /** Waits until queued lines are written (used right before the process dies). */
    fun flush(timeoutMillis: Long) {
        try {
            executor.submit {}.get(timeoutMillis, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            // Timed out or interrupted: nothing more we can do.
        }
    }
}
