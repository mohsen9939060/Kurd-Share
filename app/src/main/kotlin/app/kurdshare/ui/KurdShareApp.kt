package app.kurdshare.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.core.i18n.LanguageController
import app.kurdshare.ui.discovery.DiscoveryViewModel
import app.kurdshare.ui.navigation.AppNavHost
import app.kurdshare.ui.navigation.Navigator
import app.kurdshare.ui.settings.BackupViewModel
import app.kurdshare.ui.settings.SettingsViewModel
import app.kurdshare.ui.theme.KurdShareTheme
import app.kurdshare.ui.theme.ThemeId

/**
 * Root composable: resolves the theme (saved choice, else system default),
 * applies it, keeps the system bars readable, and hosts navigation.
 */
@Composable
fun KurdShareApp(
    viewModel: SettingsViewModel,
    backupViewModel: BackupViewModel,
    discoveryViewModel: DiscoveryViewModel,
    onSystemBars: (dark: Boolean) -> Unit,
) {
    val settings by viewModel.state.collectAsState()
    val themeId = settings.theme ?: ThemeId.default(isSystemInDarkTheme())

    LaunchedEffect(themeId) { onSystemBars(themeId.palette.isDark) }

    // The back stack survives language changes (the activity restarts) and process death.
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
    var language by remember { mutableStateOf(LanguageController.current()) }

    // Show nothing until the saved theme is read (avoids a flash of the wrong theme).
    if (!settings.loaded) return

    BackHandler(enabled = navigator.canGoBack) { navigator.back() }

    KurdShareTheme(themeId = themeId) {
        AppNavHost(
            navigator = navigator,
            selectedTheme = themeId,
            onThemeSelected = viewModel::selectTheme,
            selectedLanguage = language,
            backupViewModel = backupViewModel,
            discoveryViewModel = discoveryViewModel,
            onLanguageSelected = { chosen: AppLanguage ->
                language = chosen
                LanguageController.apply(chosen) // AppCompat restarts the activity with the new language
            },
        )
    }
}
