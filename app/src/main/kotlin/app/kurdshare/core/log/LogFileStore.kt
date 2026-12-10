package app.kurdshare.core.log

import java.io.File
import java.io.IOException

/**
 * Append-only log file with simple rotation: when `app.log` would grow past [maxBytes],
 * it becomes `app.log.1` (the older copy is dropped). Total size stays below 2 * [maxBytes].
 * Uses only java.io, so it is unit-testable. Not meant for heavy logging.
 */
class LogFileStore(private val dir: File, private val maxBytes: Long = 256 * 1024) {
    private val current get() = File(dir, "app.log")
    private val previous get() = File(dir, "app.log.1")

    @Synchronized
    @Throws(IOException::class)
    fun append(text: String) {
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Cannot create log folder: ${dir.path}")
        val bytes = (text + "\n").toByteArray(Charsets.UTF_8)
        if (current.exists() && current.length() + bytes.size > maxBytes) rotate()
        current.appendBytes(bytes)
    }

    private fun rotate() {
        previous.delete()
        if (!current.renameTo(previous)) current.delete()
    }

    /** The last [maxLines] lines, oldest first (older file first, then the current one). */
    @Synchronized
    @Throws(IOException::class)
    fun readTail(maxLines: Int): List<String> {
        val lines = buildList {
            if (previous.exists()) addAll(previous.readLines(Charsets.UTF_8))
            if (current.exists()) addAll(current.readLines(Charsets.UTF_8))
        }
        return if (lines.size <= maxLines) lines else lines.takeLast(maxLines)
    }

    @Synchronized
    fun clear() {
        previous.delete()
        current.delete()
    }
}
