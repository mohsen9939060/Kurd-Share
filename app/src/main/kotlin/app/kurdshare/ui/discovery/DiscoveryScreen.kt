package app.kurdshare.ui.discovery

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.kurdshare.R
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.transfer.TransferState
import app.kurdshare.data.files.DownloadsSinkFactory
import app.kurdshare.core.wifidirect.DiscoveryError
import app.kurdshare.core.wifidirect.DiscoveryReadiness
import app.kurdshare.core.wifidirect.DiscoveryState
import app.kurdshare.core.wifidirect.PeerDevice
import app.kurdshare.core.wifidirect.PeerStatus
import app.kurdshare.core.wifidirect.PermissionStatus
import app.kurdshare.core.wifidirect.SystemChecks
import app.kurdshare.core.wifidirect.Readiness
import app.kurdshare.core.wifidirect.WifiDirectPermissions
import app.kurdshare.core.wifidirect.WifiDirectState
import app.kurdshare.ui.common.findActivity
import app.kurdshare.ui.components.ActionCard
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.EmptyState
import app.kurdshare.ui.components.ErrorState
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.SectionTitle
import app.kurdshare.ui.components.Tag
import app.kurdshare.ui.theme.AppPalette
import app.kurdshare.ui.theme.LocalAppPalette

@StringRes
private fun DiscoveryError.messageRes(): Int = when (this) {
    DiscoveryError.BUSY -> R.string.discovery_error_busy
    DiscoveryError.UNSUPPORTED -> R.string.discovery_error_unsupported
    DiscoveryError.FAILED -> R.string.discovery_error_failed
    DiscoveryError.PERMISSION -> R.string.discovery_error_permission
}

@StringRes
private fun PeerStatus.labelRes(): Int = when (this) {
    PeerStatus.AVAILABLE -> R.string.peer_status_available
    PeerStatus.CONNECTED -> R.string.peer_status_connected
    PeerStatus.INVITED -> R.string.peer_status_invited
    PeerStatus.UNAVAILABLE -> R.string.peer_status_unavailable
    PeerStatus.FAILED -> R.string.peer_status_failed
}

private fun PeerStatus.color(palette: AppPalette): Color = when (this) {
    PeerStatus.AVAILABLE -> palette.ok
    PeerStatus.CONNECTED -> palette.info
    PeerStatus.INVITED -> palette.warn
    PeerStatus.UNAVAILABLE -> palette.textDim
    PeerStatus.FAILED -> palette.bad
}

private fun openIntent(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        AppLog.w("Discovery", "No screen can handle this settings request", error)
    }
}

private fun openSettings(context: Context, action: String, forThisApp: Boolean = false) {
    val intent = Intent(action)
    if (forThisApp) intent.data = Uri.fromParts("package", context.packageName, null)
    try {
        context.startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        AppLog.w("Discovery", "Settings screen not available: $action", error)
    }
}

/** Finds nearby phones. Shows one card for whatever blocks the search (support, permission, Location, Wi-Fi). */
@Composable
fun DiscoveryScreen(viewModel: DiscoveryViewModel, onBack: () -> Unit, onOpenAppPicker: () -> Unit) {
    val context = LocalContext.current
    val sdk = Build.VERSION.SDK_INT
    val requiredPermissions = remember(sdk) { WifiDirectPermissions.required(sdk) }
    val state by viewModel.state.collectAsState()
    val linkState by viewModel.linkState.collectAsState()
    val transferState by viewModel.transferState.collectAsState()
    val preparingApp by viewModel.preparingApp.collectAsState()
    val installState by viewModel.installState.collectAsState()

    // Bumped when the screen resumes or a permission answer arrives, so the checks below run again.
    var refreshTick by remember { mutableIntStateOf(0) }
    var requestedBefore by rememberSaveable { mutableStateOf(false) }

    val granted = remember(refreshTick) { SystemChecks.permissionsGranted(context, sdk) }
    val locationEnabled = remember(refreshTick) { SystemChecks.locationEnabled(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        requestedBefore = true
        AppLog.i("Discovery", "Permission answer: ${result.values.count { it }} of ${result.size} granted")
        refreshTick += 1
    }

    // Android 9 and older: saving into Downloads needs a permission, asked when the user accepts a file.
    var storageDenied by remember { mutableStateOf(false) }
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        AppLog.i("Discovery", "Storage permission answer: $granted")
        storageDenied = !granted
        if (granted) viewModel.acceptIncoming() else viewModel.declineIncoming()
    }
    // Android 13+: notification permission (the transfer works without it, only the notification stays hidden).
    var notificationTick by remember { mutableIntStateOf(0) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationTick += 1
    }
    val notificationsMissing = remember(refreshTick, notificationTick) {
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.sendFile(uri)
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onScreenStarted()
                Lifecycle.Event.ON_RESUME -> refreshTick += 1
                Lifecycle.Event.ON_STOP -> viewModel.onScreenStopped()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            viewModel.onScreenStopped()
        }
    }

    // While a connection is being set up, Back cancels it. Once connected, Back just leaves the screen
    // (the connection stays alive with its notification; "Disconnect" ends it).
    BackHandler(enabled = linkState !is LinkState.Idle && linkState !is LinkState.Connected) { viewModel.disconnect() }

    val readiness = DiscoveryReadiness.evaluate(
        supported = state.supported,
        permissionGranted = granted,
        locationRequired = WifiDirectPermissions.needsLocationService(sdk),
        locationEnabled = locationEnabled,
        p2pEnabled = state.p2pEnabled,
    )

    // Booleans only: this line tells us exactly what blocked the search.
    LaunchedEffect(readiness, granted, locationEnabled, state.p2pEnabled) {
        AppLog.i("Discovery", "Readiness: $readiness (permission=$granted, location=$locationEnabled, p2p=${state.p2pEnabled})")
    }

    // Search automatically when everything is ready, and again whenever a connection attempt has ended
    // (the list of phones may have been cleared). Not again after the user pressed Stop.
    val linkIdle = linkState is LinkState.Idle
    LaunchedEffect(readiness, linkIdle) {
        if (readiness == Readiness.READY && linkIdle && state.discovery is DiscoveryState.Idle) viewModel.startDiscovery()
    }

    ScreenScaffold(title = stringResource(R.string.discovery_title), onBack = onBack) {
        Text(
            text = stringResource(R.string.discovery_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (readiness) {
            Readiness.UNSUPPORTED -> AppCard {
                EmptyState(
                    title = stringResource(R.string.unsupported_title),
                    message = stringResource(R.string.unsupported_message),
                )
            }
            Readiness.NEEDS_PERMISSION -> {
                val activity = context.findActivity()
                val showRationale = activity != null && requiredPermissions.any {
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                }
                val status = WifiDirectPermissions.status(granted = false, requestedBefore, showRationale)
                val explanation = if (WifiDirectPermissions.needsLocationService(sdk)) {
                    R.string.perm_rationale_location
                } else {
                    R.string.perm_rationale_nearby
                }
                if (status == PermissionStatus.DENIED_PERMANENTLY) {
                    ActionCard(
                        title = stringResource(R.string.perm_title),
                        description = stringResource(R.string.perm_denied_forever),
                        buttonLabel = stringResource(R.string.perm_open_settings),
                        onClick = { openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, forThisApp = true) },
                    )
                } else {
                    ActionCard(
                        title = stringResource(R.string.perm_title),
                        description = stringResource(explanation),
                        buttonLabel = stringResource(R.string.perm_allow),
                        onClick = { permissionLauncher.launch(requiredPermissions.toTypedArray()) },
                    )
                }
            }
            Readiness.NEEDS_LOCATION -> ActionCard(
                title = stringResource(R.string.location_title),
                description = stringResource(R.string.location_message),
                buttonLabel = stringResource(R.string.location_open),
                onClick = { openSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS) },
            )
            Readiness.CHECKING -> AppCard { LoadingState(message = stringResource(R.string.discovery_checking)) }
            Readiness.WIFI_OFF -> ActionCard(
                title = stringResource(R.string.wifi_title),
                description = stringResource(R.string.wifi_message),
                buttonLabel = stringResource(R.string.wifi_open),
                onClick = { openSettings(context, Settings.ACTION_WIFI_SETTINGS) },
            )
            Readiness.READY -> if (linkState is LinkState.Idle) {
                ReadyContent(
                    state = state,
                    onSearch = viewModel::startDiscovery,
                    onStop = viewModel::stopDiscovery,
                    onConnect = viewModel::connectTo,
                )
            } else {
                LinkPanel(
                    state = linkState,
                    onCodeAnswer = viewModel::confirmCode,
                    onCancel = viewModel::disconnect,
                    onDismissError = viewModel::dismissLinkError,
                )
                if (linkState is LinkState.Connected) {
                    if (notificationsMissing && transferState is TransferState.Idle) {
                        ActionCard(
                            title = stringResource(R.string.notif_hint_title),
                            description = stringResource(R.string.notif_hint_desc),
                            buttonLabel = stringResource(R.string.notif_allow),
                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                    if (storageDenied) {
                        Text(
                            text = stringResource(R.string.storage_denied),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalAppPalette.current.bad,
                        )
                    }
                    TransferPanel(
                        state = transferState,
                        preparing = preparingApp,
                        peerName = (linkState as LinkState.Connected).peerName,
                        onPickFile = { filePicker.launch(arrayOf("*/*")) },
                        onPickApp = onOpenAppPicker,
                        onAccept = {
                            if (DownloadsSinkFactory.hasLegacyPermission(context)) {
                                viewModel.acceptIncoming()
                            } else {
                                storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }
                        },
                        onDecline = viewModel::declineIncoming,
                        onCancel = viewModel::cancelTransfer,
                        onAcknowledge = viewModel::acknowledgeTransfer,
                        receivedApp = { uri ->
                            ReceivedAppPanel(
                                uri = uri,
                                installState = installState,
                                inspect = viewModel::inspectBundle,
                                canInstall = viewModel::canInstallApps,
                                onInstall = { viewModel.installBundle(uri) },
                                onOpenSettings = { openIntent(context, viewModel.unknownSourcesSettingsIntent()) },
                                onResetInstall = viewModel::resetInstall,
                            )
                        },
                    )
                    OutlinedButton(onClick = viewModel::disconnect, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.link_disconnect))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyContent(
    state: WifiDirectState,
    onSearch: () -> Unit,
    onStop: () -> Unit,
    onConnect: (PeerDevice) -> Unit,
) {
    state.thisDeviceName?.let { name ->
        Text(
            text = stringResource(R.string.discovery_this_device, name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val discovery = state.discovery
    if (discovery is DiscoveryState.Error) {
        AppCard {
            ErrorState(onRetry = onSearch, message = stringResource(discovery.error.messageRes()))
        }
        return
    }

    val searching = discovery is DiscoveryState.Discovering
    if (state.peers.isEmpty()) {
        AppCard {
            if (searching) {
                LoadingState(message = stringResource(R.string.discovery_searching))
            } else {
                EmptyState(
                    title = stringResource(R.string.discovery_none_title),
                    message = stringResource(R.string.discovery_none_message),
                    action = {
                        Button(onClick = onSearch, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.discovery_search_again))
                        }
                    },
                )
            }
        }
    } else {
        SectionTitle(stringResource(R.string.discovery_found_title))
        state.peers.forEach { peer -> PeerRow(peer, onConnect = { onConnect(peer) }) }
        if (searching) {
            Text(
                text = stringResource(R.string.discovery_searching),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (searching) {
        OutlinedButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.discovery_stop))
        }
    } else if (state.peers.isNotEmpty()) {
        Button(onClick = onSearch, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.discovery_search_again))
        }
    }
}

@Composable
private fun PeerRow(peer: PeerDevice, onConnect: () -> Unit) {
    val palette = LocalAppPalette.current
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = peer.name.ifEmpty { stringResource(R.string.peer_unknown_name) },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Tag(stringResource(peer.status.labelRes()), peer.status.color(palette))
            }
            if (peer.status == PeerStatus.AVAILABLE) {
                Button(onClick = onConnect, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.peer_connect))
                }
            }
        }
    }
}
