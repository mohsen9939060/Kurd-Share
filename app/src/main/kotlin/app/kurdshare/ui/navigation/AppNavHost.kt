package app.kurdshare.ui.navigation

import androidx.compose.runtime.Composable
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.about.AboutScreen
import app.kurdshare.ui.dev.StatesPreviewScreen
import app.kurdshare.ui.home.HomeScreen
import app.kurdshare.ui.settings.SettingsScreen
import app.kurdshare.ui.theme.ThemeId

/** Shows the screen on top of the [navigator] stack. */
@Composable
fun AppNavHost(
    navigator: Navigator,
    selectedTheme: ThemeId,
    onThemeSelected: (ThemeId) -> Unit,
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    when (navigator.current) {
        Destination.HOME -> HomeScreen(
            onOpenSettings = { navigator.navigate(Destination.SETTINGS) },
        )
        Destination.SETTINGS -> SettingsScreen(
            selectedTheme = selectedTheme,
            onThemeSelected = onThemeSelected,
            selectedLanguage = selectedLanguage,
            onLanguageSelected = onLanguageSelected,
            onOpenAbout = { navigator.navigate(Destination.ABOUT) },
            onOpenStatesPreview = { navigator.navigate(Destination.STATES_PREVIEW) },
            onBack = { navigator.back() },
        )
        Destination.ABOUT -> AboutScreen(onBack = { navigator.back() })
        Destination.STATES_PREVIEW -> StatesPreviewScreen(onBack = { navigator.back() })
    }
}
