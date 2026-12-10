package app.kurdshare.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kurdshare.R
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.components.NavRow
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.SectionTitle
import app.kurdshare.ui.theme.ThemeId

/** Settings: appearance (theme + language), a live theme preview, data, and links to other screens. */
@Composable
fun SettingsScreen(
    selectedTheme: ThemeId,
    onThemeSelected: (ThemeId) -> Unit,
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
) {
    ScreenScaffold(title = stringResource(R.string.settings_title), onBack = onBack) {
        AppearanceCard(
            selectedTheme = selectedTheme,
            onThemeSelected = onThemeSelected,
            selectedLanguage = selectedLanguage,
            onLanguageSelected = onLanguageSelected,
        )
        ThemePreviewCard()
        SectionTitle(stringResource(R.string.settings_data_title))
        NavRow(label = stringResource(R.string.settings_backup), onClick = onOpenBackup)
        SectionTitle(stringResource(R.string.settings_more_title))
        NavRow(label = stringResource(R.string.settings_diagnostics), onClick = onOpenDiagnostics)
        NavRow(label = stringResource(R.string.settings_about), onClick = onOpenAbout)
    }
}
