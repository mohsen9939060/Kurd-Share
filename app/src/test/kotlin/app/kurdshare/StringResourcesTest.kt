package app.kurdshare

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Guards the i18n rule: every language must contain exactly the same
 * string keys as the default (English) file, and no value may be empty.
 * Runs on the plain JVM (the working directory is the `app` module).
 */
class StringResourcesTest {
    private val resDir = File("src/main/res")
    private val locales = listOf("values-fa", "values-ckb")

    private fun load(dir: String): Map<String, String> {
        val file = File(resDir, "$dir/strings.xml")
        assertTrue("Missing file: ${file.path}", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length)
            .map { nodes.item(it) as Element }
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }

    @Test
    fun everyLocaleHasSameKeysAsDefault() {
        val base = load("values").keys
        for (locale in locales) {
            assertEquals("Key mismatch in $locale", base, load(locale).keys)
        }
    }

    @Test
    fun noValueIsEmpty() {
        for (dir in listOf("values") + locales) {
            load(dir).forEach { (key, value) ->
                assertTrue("Empty string '$key' in $dir", value.isNotBlank())
            }
        }
    }
}
