package app.kurdshare.core.diagnostics

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun store() = CrashStore(File(folder.root, "crash"))

    @Test
    fun noCrashByDefault() {
        assertNull(store().read())
    }

    @Test
    fun saveReadAndOverwrite() {
        val s = store()
        s.save("first")
        assertEquals("first", s.read())
        s.save("second")
        assertEquals("second", s.read())
    }

    @Test
    fun clearForgetsTheCrash() {
        val s = store()
        s.save("boom")
        s.clear()
        assertNull(s.read())
    }

    @Test
    fun reportContainsTimeThreadAndStack() {
        val text = CrashReportFormatter.format(0L, "main", RuntimeException("boom"))
        assertTrue(text.contains("Time: 1970-01-01T00:00:00.000Z"))
        assertTrue(text.contains("Thread: main"))
        assertTrue(text.contains("java.lang.RuntimeException: boom"))
    }
}
