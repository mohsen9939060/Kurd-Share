package app.kurdshare.core.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsReportTest {
    private val info = DeviceInfo(
        appVersionName = "0.4.0",
        appVersionCode = 400,
        androidRelease = "14",
        sdkInt = 34,
        manufacturer = "Acme",
        model = "Phone 1",
        abis = listOf("arm64-v8a", "armeabi-v7a"),
        locale = "ckb-IQ",
        theme = "dusk",
    )

    @Test
    fun deviceLinesAreComplete() {
        val lines = info.toLines()
        assertTrue(lines.contains("App: 0.4.0 (400)"))
        assertTrue(lines.contains("Android: 14 (API 34)"))
        assertTrue(lines.contains("Device: Acme Phone 1"))
        assertTrue(lines.contains("ABIs: arm64-v8a, armeabi-v7a"))
        assertTrue(lines.contains("Locale: ckb-IQ"))
    }

    @Test
    fun reportWithoutCrashAndLog() {
        val text = DiagnosticsReport.build(info, crash = null, logLines = emptyList())
        assertTrue(text.contains("=== Last crash ===\n(none)"))
        assertTrue(text.contains("(empty)"))
        assertFalse(text.endsWith("\n"))
    }

    @Test
    fun reportContainsCrashText() {
        val text = DiagnosticsReport.build(info, crash = "Time: x\nThread: main\nboom", logLines = listOf("l1"))
        assertTrue(text.contains("Thread: main"))
        assertTrue(text.contains("l1"))
    }

    @Test
    fun logIsLimitedToTheNewestLines() {
        val lines = (1..300).map { "line$it" }
        val text = DiagnosticsReport.build(info, null, lines, maxLogLines = 5)
        assertTrue(text.contains("(last 5 lines)"))
        assertTrue(text.contains("line300"))
        assertTrue(text.contains("line296"))
        assertFalse(text.contains("line295"))
        assertEquals(5, text.lines().count { it.startsWith("line") })
    }

    @Test
    fun extraSectionsAppearAfterTheDeviceLines() {
        val text = DiagnosticsReport.build(
            info, crash = null, logLines = listOf("l1"),
            sections = listOf("Nearby phones" to listOf("Readiness: READY", "Peers seen: 2")),
        )
        assertTrue(text.contains("=== Nearby phones ===\nReadiness: READY\nPeers seen: 2"))
        assertTrue("sections come before the crash part", text.indexOf("=== Nearby phones ===") < text.indexOf("=== Last crash ==="))
        assertTrue(text.indexOf("Locale: ckb-IQ") < text.indexOf("=== Nearby phones ==="))
    }
}
