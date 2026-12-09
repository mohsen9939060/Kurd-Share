package app.kurdshare.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeIdTest {
    @Test
    fun keysAreUniqueAndRoundTrip() {
        val keys = ThemeId.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        ThemeId.entries.forEach { assertEquals(it, ThemeId.fromKey(it.key)) }
    }

    @Test
    fun unknownOrMissingKeyGivesNull() {
        assertNull(ThemeId.fromKey(null))
        assertNull(ThemeId.fromKey(""))
        assertNull(ThemeId.fromKey("neon"))
    }

    @Test
    fun defaultFollowsSystemDarkMode() {
        assertEquals(ThemeId.DUSK, ThemeId.default(systemDark = true))
        assertEquals(ThemeId.SUN, ThemeId.default(systemDark = false))
    }
}
