package app.kurdshare.ui.apps

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.kurdshare.R
import app.kurdshare.core.log.AppLog
import app.kurdshare.data.apps.AppCatalog
import app.kurdshare.data.apps.InstalledApp
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.EmptyState
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.UiState
import app.kurdshare.ui.components.UiStateHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lists the apps the user installed; tapping one (after a confirmation) sends it to the connected phone. */
@Composable
fun AppPickerScreen(onBack: () -> Unit, onPick: (packageName: String) -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<UiState<List<InstalledApp>>>(UiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<InstalledApp?>(null) }

    LaunchedEffect(reloadKey) {
        state = UiState.Loading
        state = try {
            val apps = withContext(Dispatchers.IO) { AppCatalog.load(context) }
            if (apps.isEmpty()) UiState.Empty else UiState.Content(apps)
        } catch (error: Exception) {
            AppLog.w("Apps", "Could not list apps: ${error.javaClass.simpleName}")
            UiState.Error(error)
        }
    }

    ScreenScaffold(title = stringResource(R.string.apps_title), onBack = onBack) {
        Text(
            text = stringResource(R.string.apps_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.apps_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        UiStateHost(
            state = state,
            onRetry = { reloadKey += 1 },
            empty = {
                AppCard {
                    EmptyState(
                        title = stringResource(R.string.apps_empty_title),
                        message = stringResource(R.string.apps_empty_message),
                    )
                }
            },
        ) { apps ->
            val shown = apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
            if (shown.isEmpty()) {
                AppCard { EmptyState(title = stringResource(R.string.apps_no_match), message = "") }
            } else {
                shown.forEach { app -> AppRow(app, onClick = { selected = app }) }
            }
        }
    }

    selected?.let { app ->
        val size = Formatter.formatShortFileSize(context, app.sizeBytes)
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(stringResource(R.string.apps_confirm_title, app.label)) },
            text = {
                Text(stringResource(R.string.apps_confirm_text, app.versionName.ifEmpty { app.versionCode.toString() }, size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selected = null
                        onPick(app.packageName)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.apps_confirm_send)) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.apps_confirm_cancel))
                }
            },
        )
    }
}

@Composable
private fun AppRow(app: InstalledApp, onClick: () -> Unit) {
    val context = LocalContext.current
    AppCard {
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            app.icon?.let { bitmap ->
                Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.apps_row_details,
                        app.versionName.ifEmpty { app.versionCode.toString() },
                        Formatter.formatShortFileSize(context, app.sizeBytes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
