package app.kurdshare.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Central color tokens. Every color is defined with HSL so the look can be
 * changed in this single file.
 *
 * NOTE: this is a temporary single palette for the project skeleton.
 * Step 2 replaces it with five switchable themes.
 */
object ColorTokens {
    val Background = Color.hsl(214f, 0.60f, 0.97f)
    val Surface = Color.hsl(0f, 0f, 1f)
    val OnSurface = Color.hsl(230f, 0.46f, 0.13f)
    val OnSurfaceDim = Color.hsl(230f, 0.18f, 0.34f)
    val Accent = Color.hsl(44f, 0.99f, 0.40f)
    val OnAccent = Color.hsl(0f, 0f, 1f)
}
