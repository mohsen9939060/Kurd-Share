package app.kurdshare.core.diagnostics

import app.kurdshare.core.log.LogFormatter
import java.io.File
import java.io.IOException

/** Builds the text saved when the app crashes. Pure function. */
object CrashReportFormatter {
    fun format(timeMillis: Long, threadName: String, error: Throwable): String =
        buildString {
            appendLine("Time: ${LogFormatter.timestamp(timeMillis)}")
            appendLine("Thread: $threadName")
            append(LogFormatter.stackTrace(error))
        }
}

/** Keeps only the most recent crash report in one file. */
class CrashStore(private val dir: File) {
    private val file get() = File(dir, "last_crash.txt")

    @Synchronized
    @Throws(IOException::class)
    fun save(text: String) {
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Cannot create crash folder: ${dir.path}")
        file.writeText(text, Charsets.UTF_8)
    }

    /** The last crash report, or null if there is none. */
    @Synchronized
    @Throws(IOException::class)
    fun read(): String? = if (file.exists()) file.readText(Charsets.UTF_8) else null

    @Synchronized
    fun clear() {
        file.delete()
    }
}
