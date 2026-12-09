package app.kurdshare.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Central color tokens. EVERY color of the app is defined here with HSL
 * (hue 0-360, saturation 0-100, lightness 0-100), so the look can be changed
 * in this single file. The values mirror the themes of docs/Manual.html.
 *
 * Themes: three light (Sun, Sky, Mint), one calm dark (Dusk), one custom (Flag).
 */
private fun hsl(h: Int, s: Int, l: Int): Color = Color.hsl(h.toFloat(), s / 100f, l / 100f)

object ColorTokens {

    val Sun = AppPalette(
        isDark = false,
        background = hsl(42, 60, 96),
        backgroundSoft = hsl(40, 45, 93),
        surface = hsl(0, 0, 100),
        surfaceAlt = hsl(40, 40, 95),
        line = hsl(38, 25, 84),
        text = hsl(30, 40, 12),
        textDim = hsl(30, 18, 32),
        textFaint = hsl(30, 14, 38),
        accent = hsl(34, 96, 33),
        onAccent = hsl(0, 0, 100),
        ok = hsl(160, 80, 24),
        warn = hsl(30, 90, 30),
        bad = hsl(352, 74, 42),
        info = hsl(210, 80, 36),
    )

    val Sky = AppPalette(
        isDark = false,
        background = hsl(206, 70, 97),
        backgroundSoft = hsl(210, 50, 94),
        surface = hsl(0, 0, 100),
        surfaceAlt = hsl(210, 45, 96),
        line = hsl(212, 30, 86),
        text = hsl(215, 45, 13),
        textDim = hsl(215, 18, 33),
        textFaint = hsl(215, 14, 40),
        accent = hsl(208, 85, 36),
        onAccent = hsl(0, 0, 100),
        ok = hsl(166, 84, 25),
        warn = hsl(34, 92, 30),
        bad = hsl(352, 74, 42),
        info = hsl(224, 70, 42),
    )

    val Mint = AppPalette(
        isDark = false,
        background = hsl(150, 35, 96),
        backgroundSoft = hsl(152, 28, 93),
        surface = hsl(0, 0, 100),
        surfaceAlt = hsl(150, 28, 95),
        line = hsl(150, 18, 85),
        text = hsl(165, 40, 11),
        textDim = hsl(165, 16, 31),
        textFaint = hsl(165, 12, 36),
        accent = hsl(162, 85, 24),
        onAccent = hsl(0, 0, 100),
        ok = hsl(146, 70, 26),
        warn = hsl(34, 92, 30),
        bad = hsl(352, 74, 42),
        info = hsl(205, 80, 34),
    )

    val Dusk = AppPalette(
        isDark = true,
        background = hsl(220, 8, 13),
        backgroundSoft = hsl(220, 8, 11),
        surface = hsl(220, 8, 17),
        surfaceAlt = hsl(220, 8, 21),
        line = hsl(220, 8, 28),
        text = hsl(220, 10, 90),
        textDim = hsl(220, 8, 70),
        textFaint = hsl(220, 8, 66),
        accent = hsl(40, 80, 62),
        onAccent = hsl(30, 40, 10),
        ok = hsl(155, 45, 58),
        warn = hsl(42, 80, 64),
        bad = hsl(355, 70, 72),
        info = hsl(205, 65, 70),
    )

    val Flag = AppPalette(
        isDark = false,
        background = hsl(48, 50, 96),
        backgroundSoft = hsl(44, 40, 93),
        surface = hsl(0, 0, 100),
        surfaceAlt = hsl(46, 40, 95),
        line = hsl(40, 20, 84),
        text = hsl(150, 35, 12),
        textDim = hsl(150, 14, 31),
        textFaint = hsl(150, 12, 36),
        accent = hsl(357, 75, 42),
        onAccent = hsl(0, 0, 100),
        ok = hsl(145, 100, 22),
        warn = hsl(34, 92, 30),
        bad = hsl(357, 75, 42),
        info = hsl(210, 70, 36),
    )
}
