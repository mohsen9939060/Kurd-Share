package app.kurdshare.ui.discovery

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.kurdshare.R
import app.kurdshare.core.appbundle.InstallFailure
import app.kurdshare.core.appbundle.VersionAdvice
import app.kurdshare.data.apps.BundleInfo
import app.kurdshare.nearby.InstallState
import app.kurdshare.ui.components.ActionCard
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.StatusBanner
import app.kurdshare.ui.theme.LocalAppPalette

@StringRes
private fun InstallFailure.messageRes(): Int = when (this) {
    InstallFailure.CANCELLED -> R.string.app_install_err_cancelled
    InstallFailure.BLOCKED -> R.string.app_install_err_blocked
    InstallFailure.INVALID -> R.string.app_install_err_invalid
    InstallFailure.CONFLICT -> R.string.app_install_err_conflict
    InstallFailure.STORAGE -> R.string.app_install_err_storage
    InstallFailure.INCOMPATIBLE -> R.string.app_install_err_incompatible
    InstallFailure.TIMEOUT -> R.string.app_install_err_timeout
    InstallFailure.OTHER -> R.string.app_install_err_other
}

/**
 * Shown after a received app bundle was saved: what it is, how it compares with what is installed,
 * and an Install button that hands over to Android's own installer (with its own confirmation window).
 * Everything in the manifest comes from the sender, so it is shown as plain text and labelled unverified.
 */
@Composable
fun ReceivedAppPanel(
    uri: String,
    installState: InstallState,
    inspect: suspend (String) -> BundleInfo,
    canInstall: () -> Boolean,
    onInstall: () -> Unit,
    onOpenSettings: () -> Unit,
    onResetInstall: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val info by produceState<BundleInfo?>(initialValue = null, uri) { value = inspect(uri) }

    // The "install unknown apps" switch is changed outside the app: check again whenever we come back.
    var resumeTick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1 }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val allowed = remember(resumeTick) { canInstall() }

    when (val current = info) {
        null -> AppCard { LoadingState() }
        BundleInfo.Invalid -> StatusBanner(stringResource(R.string.app_bundle_invalid), palette.bad, urgent = true)
        BundleInfo.Unreadable -> StatusBanner(stringResource(R.string.app_bundle_unreadable), palette.bad, urgent = true)
        is BundleInfo.Ok -> {
            val context = LocalContext.current
            val manifest = current.manifest
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = manifest.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.app_recv_version, manifest.versionName.ifEmpty { manifest.versionCode.toString() }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.app_recv_size, Formatter.formatShortFileSize(context, manifest.totalSize)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = stringResource(R.string.app_recv_package, manifest.packageName),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val installedName = current.installedVersionName ?: current.installedVersionCode?.toString().orEmpty()
            val adviceText = when (current.advice) {
                VersionAdvice.NEW_APP -> stringResource(R.string.app_recv_new)
                VersionAdvice.UPDATE -> stringResource(R.string.app_recv_update, installedName)
                VersionAdvice.SAME_VERSION -> stringResource(R.string.app_recv_same, installedName)
                VersionAdvice.OLDER_VERSION -> stringResource(R.string.app_recv_older, installedName)
            }
            Text(adviceText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!current.abiCompatible) {
                Text(
                    text = stringResource(R.string.app_recv_abi_warn),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.warn,
                )
            }
            Text(
                text = stringResource(R.string.app_recv_unverified),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (installState) {
                InstallState.Idle -> if (!allowed) {
                    ActionCard(
                        title = stringResource(R.string.app_install_perm_title),
                        description = stringResource(R.string.app_install_perm_desc),
                        buttonLabel = stringResource(R.string.app_install_perm_button),
                        onClick = onOpenSettings,
                    )
                } else {
                    Button(onClick = onInstall, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.app_install_button))
                    }
                }
                InstallState.Preparing -> AppCard { LoadingState(message = stringResource(R.string.app_install_preparing)) }
                InstallState.WaitingForUser -> AppCard { LoadingState(message = stringResource(R.string.app_install_waiting)) }
                InstallState.Done -> StatusBanner(stringResource(R.string.app_install_done), palette.ok)
                is InstallState.Failed -> {
                    StatusBanner(stringResource(installState.failure.messageRes()), palette.bad, urgent = true)
                    OutlinedButton(onClick = onResetInstall, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}
