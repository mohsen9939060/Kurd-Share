package app.kurdshare.core.log

import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Turns log data into plain text. Pure functions: no Android classes. */
object LogFormatter {
    /** UTC timestamp, e.g. 2026-12-10T08:15:30.123Z. A new formatter per call (SimpleDateFormat is not thread-safe). */
    fun timestamp(timeMillis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(timeMillis))
    }

    /** One entry as text: `2026-12-10T08:15:30.123Z I/Tag: message`. */
    fun format(entry: LogEntry): String =
        "${timestamp(entry.timeMillis)} ${entry.level.letter}/${entry.tag}: ${entry.message}"

    /** Full stack trace (including causes) as text. */
    fun stackTrace(throwable: Throwable): String {
        val writer = StringWriter()
        throwable.printStackTrace(PrintWriter(writer))
        return writer.toString().trimEnd()
    }
}
