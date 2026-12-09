package app.kurdshare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import app.kurdshare.core.i18n.AppLanguage

/**
 * App-wide theme: colors from the chosen [ThemeId], bundled font, and the
 * layout direction (RTL for Persian/Kurdish, LTR for English) derived from the
 * language that is actually active.
 */
@Composable
fun KurdShareTheme(themeId: ThemeId, content: @Composable () -> Unit) {
    val palette = themeId.palette
    val colorScheme = remember(themeId) { palette.toColorScheme() }
    val typography = remember { appTypography() }

    val language = LocalConfiguration.current.locales[0].language
    val direction = if (AppLanguage.isRtlLanguage(language)) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppPalette provides palette,
        LocalLayoutDirection provides direction,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}
