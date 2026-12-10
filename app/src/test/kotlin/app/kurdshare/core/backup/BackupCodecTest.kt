package app.kurdshare.core.backup

import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.theme.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private fun decodeOk(text: String): BackupData {
        val result = BackupCodec.decode(text)
        assertTrue("Expected success but got $result", result is BackupResult.Success)
        return (result as BackupResult.Success).data
    }

    private fun decodeError(text: String): BackupError {
        val result = BackupCodec.decode(text)
        assertTrue("Expected failure but got $result", result is BackupResult.Failure)
        return (result as BackupResult.Failure).error
    }

    @Test
    fun roundTripKeepsThemeAndLanguage() {
        for (data in listOf(
            BackupData(ThemeId.DUSK, AppLanguage.CKB),
            BackupData(ThemeId.SUN, AppLanguage.SYSTEM),
            BackupData(ThemeId.FLAG, AppLanguage.EN),
            BackupData(null, null),
        )) {
            assertEquals(data, decodeOk(BackupCodec.encode(data, "0.4.0", 0L)))
        }
    }

    @Test
    fun everyThemeAndLanguageSurvivesARoundTrip() {
        for (theme in ThemeId.entries) {
            for (language in AppLanguage.entries) {
                val data = BackupData(theme, language)
                assertEquals(data, decodeOk(BackupCodec.encode(data, "x", 1L)))
            }
        }
    }

    @Test
    fun unknownValuesAreIgnoredNotFatal() {
        val text = """{"app":"Kurd-Share","format":1,"settings":{"theme":"neon","language":"fr","extra":5}}"""
        assertEquals(BackupData(null, null), decodeOk(text))
    }

    @Test
    fun unknownTopLevelFieldsAreIgnored() {
        val text = """{"app":"Kurd-Share","format":1,"history":[1,2,3],"settings":{"theme":"mint"}}"""
        assertEquals(BackupData(ThemeId.MINT, null), decodeOk(text))
    }

    @Test
    fun otherFilesAreNotBackups() {
        assertEquals(BackupError.NOT_A_BACKUP, decodeError("{}"))
        assertEquals(BackupError.NOT_A_BACKUP, decodeError("""{"app":"Other","format":1,"settings":{}}"""))
    }

    @Test
    fun brokenJsonIsCorrupt() {
        assertEquals(BackupError.CORRUPT, decodeError(""))
        assertEquals(BackupError.CORRUPT, decodeError("hello"))
        assertEquals(BackupError.CORRUPT, decodeError("""{"app":"Kurd-Share","format":1"""))
    }

    @Test
    fun badFormatNumbers() {
        assertEquals(BackupError.CORRUPT, decodeError("""{"app":"Kurd-Share","settings":{}}"""))
        assertEquals(BackupError.CORRUPT, decodeError("""{"app":"Kurd-Share","format":0,"settings":{}}"""))
        assertEquals(BackupError.UNSUPPORTED_VERSION, decodeError("""{"app":"Kurd-Share","format":2,"settings":{}}"""))
    }

    @Test
    fun missingSettingsObjectIsCorrupt() {
        assertEquals(BackupError.CORRUPT, decodeError("""{"app":"Kurd-Share","format":1}"""))
    }

    @Test
    fun suggestedFileNameUsesUtcDate() {
        assertEquals("kurd-share-backup-19700101.json", BackupFileName.suggest(0L))
        assertEquals("kurd-share-backup-20231114.json", BackupFileName.suggest(1_700_000_000_000L))
    }
}
