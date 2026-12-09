package app.kurdshare.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/** Accessibility guard: every text/background pair of every theme must reach WCAG AA (4.5:1). */
class ThemeContrastTest {
    private fun luminance(color: Color): Double {
        val argb = color.toArgb()
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun ratio(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun everyThemeMeetsContrastAA() {
        for (id in ThemeId.entries) {
            val p = id.palette
            val pairs = listOf(
                "text/background" to ratio(p.text, p.background),
                "text/surface" to ratio(p.text, p.surface),
                "textDim/surface" to ratio(p.textDim, p.surface),
                "textFaint/surface" to ratio(p.textFaint, p.surface),
                "textFaint/surfaceAlt" to ratio(p.textFaint, p.surfaceAlt),
                "onAccent/accent" to ratio(p.onAccent, p.accent),
                "accent/surface" to ratio(p.accent, p.surface),
                "ok/surface" to ratio(p.ok, p.surface),
                "warn/surface" to ratio(p.warn, p.surface),
                "bad/surface" to ratio(p.bad, p.surface),
                "info/surface" to ratio(p.info, p.surface),
            )
            for ((name, value) in pairs) {
                assertTrue("Theme ${id.key}: $name is %.2f (needs 4.5)".format(value), value >= 4.5)
            }
        }
    }

    @Test
    fun exactlyFiveThemesWithOneDark() {
        assertTrue(ThemeId.entries.size == 5)
        assertTrue(ThemeId.entries.count { it.palette.isDark } == 1)
    }
}
