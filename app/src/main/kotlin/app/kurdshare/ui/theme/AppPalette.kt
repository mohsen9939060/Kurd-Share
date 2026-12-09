package app.kurdshare.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** All semantic colors of one theme. Values live in [ColorTokens]. */
@Immutable
data class AppPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundSoft: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val line: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val bad: Color,
    val info: Color,
) {
    /** Maps the palette to a Material 3 color scheme (so every M3 component follows the theme). */
    fun toColorScheme(): ColorScheme {
        val accentSoft = accent.copy(alpha = 0.13f).compositeOver(surface)
        val badSoft = bad.copy(alpha = 0.10f).compositeOver(surface)
        return if (isDark) {
            darkColorScheme(
                primary = accent, onPrimary = onAccent,
                primaryContainer = accentSoft, onPrimaryContainer = text,
                secondary = accent, onSecondary = onAccent,
                secondaryContainer = surfaceAlt, onSecondaryContainer = text,
                tertiary = info, onTertiary = background,
                background = background, onBackground = text,
                surface = surface, onSurface = text,
                surfaceVariant = surfaceAlt, onSurfaceVariant = textDim,
                surfaceContainerLowest = backgroundSoft, surfaceContainerLow = background,
                surfaceContainer = surface, surfaceContainerHigh = surfaceAlt,
                surfaceContainerHighest = surfaceAlt,
                outline = textFaint, outlineVariant = line,
                error = bad, onError = background, errorContainer = badSoft, onErrorContainer = text,
            )
        } else {
            lightColorScheme(
                primary = accent, onPrimary = onAccent,
                primaryContainer = accentSoft, onPrimaryContainer = text,
                secondary = accent, onSecondary = onAccent,
                secondaryContainer = surfaceAlt, onSecondaryContainer = text,
                tertiary = info, onTertiary = surface,
                background = background, onBackground = text,
                surface = surface, onSurface = text,
                surfaceVariant = surfaceAlt, onSurfaceVariant = textDim,
                surfaceContainerLowest = surface, surfaceContainerLow = backgroundSoft,
                surfaceContainer = surfaceAlt, surfaceContainerHigh = surfaceAlt,
                surfaceContainerHighest = backgroundSoft,
                outline = textFaint, outlineVariant = line,
                error = bad, onError = surface, errorContainer = badSoft, onErrorContainer = text,
            )
        }
    }
}

/** Gives any composable access to the extra semantic colors (ok / warn / info ...). */
val LocalAppPalette = staticCompositionLocalOf { ColorTokens.Sun }
