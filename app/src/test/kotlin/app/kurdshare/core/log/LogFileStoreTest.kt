package app.kurdshare.core.log

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LogFileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun store(maxBytes: Long = 256 * 1024) = LogFileStore(File(folder.root, "logs"), maxBytes)

    @Test
    fun emptyStoreReadsNothing() {
        assertEquals(emptyList<String>(), store().readTail(10))
    }

    @Test
    fun appendedLinesComeBackInOrder() {
        val s = store()
        s.append("one")
        s.append("two")
        assertEquals(listOf("one", "two"), s.readTail(10))
    }

    @Test
    fun tailKeepsOnlyTheLastLines() {
        val s = store()
        listOf("a", "b", "c", "d").forEach { s.append(it) }
        assertEquals(listOf("c", "d"), s.readTail(2))
    }

    @Test
    fun rotationKeepsTwoGenerationsAndDropsTheOldest() {
        // Each line is 20 chars + newline = 21 bytes; limit 50 bytes => two lines per file.
        val s = store(maxBytes = 50)
        val lines = ('a'..'e').map { it.toString().repeat(20) }
        lines.forEach { s.append(it) }
        // a,b rotated away after c,d were rotated again; kept: c,d (old file) and e (current)
        assertEquals(lines.drop(2), s.readTail(10))
        assertTrue(File(folder.root, "logs/app.log.1").exists())
    }

    @Test
    fun multiLineEntriesAreKeptAsSeparateLines() {
        val s = store()
        s.append("first\nsecond")
        assertEquals(listOf("first", "second"), s.readTail(10))
    }

    @Test
    fun clearRemovesEverything() {
        val s = store(maxBytes = 30)
        repeat(5) { s.append("x".repeat(20)) }
        s.clear()
        assertEquals(emptyList<String>(), s.readTail(10))
        assertFalse(File(folder.root, "logs/app.log").exists())
        assertFalse(File(folder.root, "logs/app.log.1").exists())
    }
}
