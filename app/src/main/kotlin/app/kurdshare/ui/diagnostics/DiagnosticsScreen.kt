package app.kurdshare.ui.diagnostics

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kurdshare.R
import app.kurdshare.KurdShareApplication
import app.kurdshare.core.diagnostics.CrashReporter
import app.kurdshare.core.diagnostics.DeviceInfo
import app.kurdshare.core.diagnostics.DiagnosticsReport
import app.kurdshare.core.log.AppLog
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.NavRow
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.SectionTitle
import app.kurdshare.ui.components.UiState
import app.kurdshare.nearby.NearbyDiagnostics
import app.kurdshare.ui.components.UiStateHost
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the screen shows, read once from disk. */
private data class DiagnosticsData(
    val info: DeviceInfo,
    val nearby: List<String>,
    val crash: String?,
    val logLines: List<String>,
)

/**
 * Diagnostics: device and app facts, the last crash, and the recent log, with buttons to copy or
 * share one text report. Nothing leaves the phone unless the user copies or shares it.
 */
@Composable
fun DiagnosticsScreen(themeKey: String, onBack: () -> Unit, onOpenStatesPreview: () -> Unit) {
    var reloadKey by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    var state by remember { mutableStateOf<UiState<DiagnosticsData>>(UiState.Loading) }

    LaunchedEffect(reloadKey) {
        state = UiState.Loading
        state = try {
            UiState.Content(
                withContext(Dispatchers.IO) {
                    DiagnosticsData(
                        info = DeviceInfo.collect(themeKey),
                        nearby = NearbyDiagnostics.lines(context, (context.applicationContext as KurdShareApplication).hub),
                        crash = CrashReporter.lastCrash(),
                        logLines = AppLog.readTail(DiagnosticsReport.DEFAULT_MAX_LOG_LINES),
                    )
                },
            )
        } catch (error: IOException) {
            AppLog.w("Diagnostics", "Could not read diagnostics data", error)
            UiState.Error(error)
        }
    }

    ScreenScaffold(title = stringResource(R.string.diagnostics_title), onBack = onBack) {
        Text(
            text = stringResource(R.string.diagnostics_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        UiStateHost(
            state = state,
            onRetry = { reloadKey += 1 },
            empty = {},
        ) { data ->
            DiagnosticsContent(data = data, onChanged = { reloadKey += 1 })
        }
        NavRow(label = stringResource(R.string.diag_states_preview), onClick = onOpenStatesPreview)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticsContent(data: DiagnosticsData, onChanged: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<Int?>(null) }
    val report = remember(data) {
        DiagnosticsReport.build(data.info, data.crash, data.logLines, sections = listOf("Nearby phones" to data.nearby))
    }
    val chooserTitle = stringResource(R.string.diag_share_chooser)

    SectionTitle(stringResource(R.string.diag_device_title))
    AppCard { MonoText(data.info.toLines().joinToString("\n")) }

    SectionTitle(stringResource(R.string.diag_nearby_title))
    AppCard { MonoText(data.nearby.joinToString("\n")) }

    SectionTitle(stringResource(R.string.diag_crash_title))
    AppCard {
        if (data.crash == null) {
            Text(
                text = stringResource(R.string.diag_crash_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            Column {
                MonoText(data.crash)
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) { CrashReporter.clear() }
                        onChanged()
                    },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.diag_clear_crash)) }
            }
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = {
                clipboard.setText(AnnotatedString(report))
                notice = R.string.diag_copied
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.diag_copy)) }
        OutlinedButton(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                try {
                    context.startActivity(Intent.createChooser(send, chooserTitle))
                } catch (error: android.content.ActivityNotFoundException) {
                    AppLog.w("Diagnostics", "No app can share text", error)
                }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.diag_share)) }
    }
    notice?.let { res ->
        Text(
            text = stringResource(res),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }

    SectionTitle(stringResource(R.string.diag_log_title))
    AppCard {
        if (data.logLines.isEmpty()) {
            Text(
                text = stringResource(R.string.diag_log_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            MonoText(data.logLines.joinToString("\n"))
        }
    }
    OutlinedButton(
        onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { AppLog.clear() }
                onChanged()
            }
        },
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(stringResource(R.string.diag_clear_log)) }
}

/** Technical text: monospace, selectable, always left-to-right (it is English log data). */
@Composable
private fun MonoText(text: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        SelectionContainer {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        }
    }
}
