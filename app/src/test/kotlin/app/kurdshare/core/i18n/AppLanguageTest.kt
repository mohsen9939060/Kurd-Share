package app.kurdshare.core.i18n

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class AppLanguageTest {
    @Test
    fun tagsMapToLanguages() {
        assertEquals(AppLanguage.FA, AppLanguage.fromTag("fa"))
        assertEquals(AppLanguage.FA, AppLanguage.fromTag("fa-IR"))
        assertEquals(AppLanguage.CKB, AppLanguage.fromTag("ckb"))
        assertEquals(AppLanguage.CKB, AppLanguage.fromTag("ckb-IQ"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en-US"))
    }

    @Test
    fun missingOrUnsupportedTagMeansSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("fr"))
    }

    @Test
    fun rtlDetection() {
        assertTrue(AppLanguage.isRtlLanguage("fa"))
        assertTrue(AppLanguage.isRtlLanguage("ckb"))
        assertTrue(AppLanguage.isRtlLanguage("AR"))
        assertFalse(AppLanguage.isRtlLanguage("en"))
    }

    @Test
    fun localesConfigMatchesLanguageEnum() {
        val file = File("src/main/res/xml/locales_config.xml")
        assertTrue("Missing ${file.path}", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("locale")
        val declared = (0 until nodes.length)
            .map { (nodes.item(it) as Element).getAttribute("android:name") }
            .toSet()
        val expected = AppLanguage.entries.mapNotNull { it.tag }.toSet()
        assertEquals("locales_config.xml must list exactly the app languages", expected, declared)
    }

    @Test
    fun everyLanguageHasItsResourceFolder() {
        for (tag in AppLanguage.entries.mapNotNull { it.tag }.filter { it != "en" }) {
            assertTrue("Missing values-$tag", File("src/main/res/values-$tag/strings.xml").exists())
        }
    }
}
