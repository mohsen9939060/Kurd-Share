package app.kurdshare.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.core.i18n.LanguageController
import app.kurdshare.ui.home.HomeScreen
import app.kurdshare.ui.settings.SettingsViewModel
import app.kurdshare.ui.theme.KurdShareTheme
import app.kurdshare.ui.theme.ThemeId

/**
 * Root composable: resolves the theme (saved choice, else system default),
 * applies it, and keeps the system bars readable in light and dark themes.
 */
@Composable
fun KurdShareApp(
    viewModel: SettingsViewModel,
    onSystemBars: (dark: Boolean) -> Unit,
) {
    val settings by viewModel.state.collectAsState()
    val themeId = settings.theme ?: ThemeId.default(isSystemInDarkTheme())

    LaunchedEffect(themeId) { onSystemBars(themeId.palette.isDark) }

    var language by remember { mutableStateOf(LanguageController.current()) }

    // Show nothing until the saved theme is read (avoids a flash of the wrong theme).
    if (!settings.loaded) return

    KurdShareTheme(themeId = themeId) {
        HomeScreen(
            selectedTheme = themeId,
            onThemeSelected = viewModel::selectTheme,
            selectedLanguage = language,
            onLanguageSelected = { chosen: AppLanguage ->
                language = chosen
                LanguageController.apply(chosen) // AppCompat restarts the activity with the new language
            },
        )
    }
}
