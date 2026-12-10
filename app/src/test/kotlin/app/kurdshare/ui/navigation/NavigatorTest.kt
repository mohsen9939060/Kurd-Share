package app.kurdshare.ui.navigation

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    @Test
    fun startsAtHomeWithNoBack() {
        val nav = Navigator()
        assertEquals(Destination.HOME, nav.current)
        assertFalse(nav.canGoBack)
        assertFalse("back at the root must report false", nav.back())
        assertEquals(Destination.HOME, nav.current)
    }

    @Test
    fun navigateThenBack() {
        val nav = Navigator()
        nav.navigate(Destination.SETTINGS)
        nav.navigate(Destination.ABOUT)
        assertEquals(Destination.ABOUT, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.SETTINGS, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.HOME, nav.current)
        assertFalse(nav.canGoBack)
    }

    @Test
    fun navigatingToCurrentScreenIsIgnored() {
        val nav = Navigator()
        nav.navigate(Destination.SETTINGS)
        nav.navigate(Destination.SETTINGS)
        assertTrue(nav.back())
        assertEquals(Destination.HOME, nav.current)
    }

    @Test
    fun emptyInitialStackFallsBackToHome() {
        assertEquals(Destination.HOME, Navigator(emptyList()).current)
    }

    @Test
    fun saverRoundTripKeepsTheStack() {
        val nav = Navigator()
        nav.navigate(Destination.SETTINGS)
        nav.navigate(Destination.STATES_PREVIEW)
        val saved = with(Navigator.Saver) { SaverScope { true }.save(nav) }
        assertNotNull(saved)
        assertEquals(listOf("HOME", "SETTINGS", "STATES_PREVIEW"), saved)
        val restored = Navigator.Saver.restore(saved!!)!!
        assertEquals(Destination.STATES_PREVIEW, restored.current)
        assertTrue(restored.back())
        assertEquals(Destination.SETTINGS, restored.current)
    }

    @Test
    fun restoreDropsUnknownScreensFromOlderVersions() {
        val restored = Navigator.Saver.restore(listOf("HOME", "REMOVED_SCREEN", "ABOUT"))!!
        assertEquals(Destination.ABOUT, restored.current)
        assertTrue(restored.back())
        assertEquals(Destination.HOME, restored.current)
        assertEquals(Destination.HOME, Navigator.Saver.restore(listOf("NOPE"))!!.current)
    }
}
