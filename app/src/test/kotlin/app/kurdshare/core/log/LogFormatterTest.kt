package app.kurdshare.core.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogFormatterTest {
    @Test
    fun timestampIsUtcIso() {
        assertEquals("1970-01-01T00:00:00.000Z", LogFormatter.timestamp(0L))
        assertEquals("2023-11-14T22:13:20.000Z", LogFormatter.timestamp(1_700_000_000_000L))
    }

    @Test
    fun entryFormatContainsLevelTagAndMessage() {
        val line = LogFormatter.format(LogEntry(0L, LogLevel.WARN, "Backup", "Restore failed"))
        assertEquals("1970-01-01T00:00:00.000Z W/Backup: Restore failed", line)
    }

    @Test
    fun stackTraceIncludesMessageAndCause() {
        val error = IllegalStateException("outer", IllegalArgumentException("inner"))
        val text = LogFormatter.stackTrace(error)
        assertTrue(text.startsWith("java.lang.IllegalStateException: outer"))
        assertTrue(text.contains("Caused by: java.lang.IllegalArgumentException: inner"))
    }

    @Test
    fun levelLettersAreUnique() {
        assertEquals(LogLevel.entries.size, LogLevel.entries.map { it.letter }.toSet().size)
    }
}
