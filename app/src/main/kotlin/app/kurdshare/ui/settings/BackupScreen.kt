package app.kurdshare.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import app.kurdshare.R
import app.kurdshare.core.backup.BackupError
import app.kurdshare.core.backup.BackupFileName
import app.kurdshare.ui.components.ActionCard
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.StatusBanner
import app.kurdshare.ui.theme.LocalAppPalette

@StringRes
private fun BackupError.messageRes(): Int = when (this) {
    BackupError.NOT_A_BACKUP -> R.string.backup_err_not_backup
    BackupError.UNSUPPORTED_VERSION -> R.string.backup_err_version
    BackupError.CORRUPT -> R.string.backup_err_corrupt
    BackupError.IO -> R.string.backup_err_io
}

/** Save the settings to one file, or restore them from a file (system file picker, no permissions). */
@Composable
fun BackupScreen(viewModel: BackupViewModel, onBack: () -> Unit) {
    val status by viewModel.status.collectAsState()
    val palette = LocalAppPalette.current
    val working = status == BackupStatus.Working

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.export(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.import(uri) }

    // Do not show an old result when the user comes back to this screen later.
    DisposableEffect(Unit) { onDispose { viewModel.dismiss() } }

    ScreenScaffold(title = stringResource(R.string.backup_title), onBack = onBack) {
        Text(
            text = stringResource(R.string.backup_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActionCard(
            title = stringResource(R.string.backup_export_title),
            description = stringResource(R.string.backup_export_desc),
            buttonLabel = stringResource(R.string.backup_export_button),
            enabled = !working,
            onClick = { exportLauncher.launch(BackupFileName.suggest(System.currentTimeMillis())) },
        )
        ActionCard(
            title = stringResource(R.string.backup_import_title),
            description = stringResource(R.string.backup_import_desc),
            buttonLabel = stringResource(R.string.backup_import_button),
            enabled = !working,
            onClick = { importLauncher.launch(arrayOf("*/*")) },
        )
        when (val current = status) {
            BackupStatus.Idle -> Unit
            BackupStatus.Working -> AppCard { LoadingState(message = stringResource(R.string.backup_working)) }
            BackupStatus.Saved -> StatusBanner(stringResource(R.string.backup_saved), palette.ok)
            BackupStatus.Restored -> StatusBanner(stringResource(R.string.backup_restored), palette.ok)
            is BackupStatus.Failed -> StatusBanner(
                text = stringResource(current.error.messageRes()),
                color = palette.bad,
                urgent = true,
            )
        }
    }
}
