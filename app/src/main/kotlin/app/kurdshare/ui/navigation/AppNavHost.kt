package app.kurdshare.ui.navigation

import androidx.compose.runtime.Composable
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.about.AboutScreen
import app.kurdshare.ui.apps.AppPickerScreen
import app.kurdshare.ui.dev.StatesPreviewScreen
import app.kurdshare.ui.diagnostics.DiagnosticsScreen
import app.kurdshare.ui.discovery.DiscoveryScreen
import app.kurdshare.ui.discovery.DiscoveryViewModel
import app.kurdshare.ui.home.HomeScreen
import app.kurdshare.ui.settings.BackupScreen
import app.kurdshare.ui.settings.BackupViewModel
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
    backupViewModel: BackupViewModel,
    discoveryViewModel: DiscoveryViewModel,
) {
    when (navigator.current) {
        Destination.HOME -> HomeScreen(
            onOpenSettings = { navigator.navigate(Destination.SETTINGS) },
            onOpenDiscovery = { navigator.navigate(Destination.DISCOVERY) },
        )
        Destination.DISCOVERY -> DiscoveryScreen(
            viewModel = discoveryViewModel,
            onBack = { navigator.back() },
            onOpenAppPicker = { navigator.navigate(Destination.APP_PICKER) },
        )
        Destination.APP_PICKER -> AppPickerScreen(
            onBack = { navigator.back() },
            onPick = { packageName ->
                discoveryViewModel.sendApp(packageName)
                navigator.back()
            },
        )
        Destination.SETTINGS -> SettingsScreen(
            selectedTheme = selectedTheme,
            onThemeSelected = onThemeSelected,
            selectedLanguage = selectedLanguage,
            onLanguageSelected = onLanguageSelected,
            onOpenBackup = { navigator.navigate(Destination.BACKUP) },
            onOpenDiagnostics = { navigator.navigate(Destination.DIAGNOSTICS) },
            onOpenAbout = { navigator.navigate(Destination.ABOUT) },
            onBack = { navigator.back() },
        )
        Destination.BACKUP -> BackupScreen(viewModel = backupViewModel, onBack = { navigator.back() })
        Destination.DIAGNOSTICS -> DiagnosticsScreen(
            themeKey = selectedTheme.key,
            onBack = { navigator.back() },
            onOpenStatesPreview = { navigator.navigate(Destination.STATES_PREVIEW) },
        )
        Destination.ABOUT -> AboutScreen(onBack = { navigator.back() })
        Destination.STATES_PREVIEW -> StatesPreviewScreen(onBack = { navigator.back() })
    }
}
