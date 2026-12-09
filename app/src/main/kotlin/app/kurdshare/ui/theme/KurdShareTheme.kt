package app.kurdshare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** App-wide Material 3 theme built from [ColorTokens]. */
@Composable
fun KurdShareTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = ColorTokens.Accent,
        onPrimary = ColorTokens.OnAccent,
        background = ColorTokens.Background,
        onBackground = ColorTokens.OnSurface,
        surface = ColorTokens.Surface,
        onSurface = ColorTokens.OnSurface,
        onSurfaceVariant = ColorTokens.OnSurfaceDim,
    )
    MaterialTheme(colorScheme = colors, content = content)
}
