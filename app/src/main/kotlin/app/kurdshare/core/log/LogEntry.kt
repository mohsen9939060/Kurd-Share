package app.kurdshare.core.log

/** Severity of a log line. [priority] matches android.util.Log constants. */
enum class LogLevel(val letter: Char, val priority: Int) {
    DEBUG('D', 3),
    INFO('I', 4),
    WARN('W', 5),
    ERROR('E', 6),
}

data class LogEntry(
    val timeMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)
