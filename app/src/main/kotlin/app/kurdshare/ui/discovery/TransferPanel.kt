package app.kurdshare.ui.discovery

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kurdshare.R
import app.kurdshare.core.appbundle.BundleFormat
import app.kurdshare.core.transfer.Direction
import app.kurdshare.core.transfer.Progress
import app.kurdshare.core.transfer.TransferError
import app.kurdshare.core.transfer.TransferState
import app.kurdshare.ui.components.ActionCard
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.ErrorState
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.StatusBanner
import app.kurdshare.ui.theme.LocalAppPalette

@StringRes
private fun TransferError.messageRes(direction: Direction?): Int = when (this) {
    TransferError.DECLINED -> R.string.transfer_err_declined
    TransferError.BUSY -> R.string.transfer_err_busy
    TransferError.NO_SPACE ->
        if (direction == Direction.SENDING) R.string.transfer_err_no_space_prepare else R.string.transfer_err_no_space
    TransferError.STORAGE -> R.string.transfer_err_storage
    TransferError.CANCELLED_BY_ME -> R.string.transfer_err_cancelled_me
    TransferError.CANCELLED_BY_PEER -> R.string.transfer_err_cancelled_peer
    TransferError.VERIFY_FAILED -> R.string.transfer_err_verify
    TransferError.SOURCE_UNREADABLE -> R.string.transfer_err_source
    TransferError.PROTOCOL -> R.string.transfer_err_protocol
    TransferError.NETWORK -> R.string.transfer_err_network
    TransferError.TIMEOUT -> R.string.transfer_err_timeout
}

/** What the user can do with files while connected: send one, answer an offer, watch progress, see the result. */
@Composable
fun TransferPanel(
    state: TransferState,
    preparing: Boolean,
    peerName: String,
    onPickFile: () -> Unit,
    onPickApp: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    onAcknowledge: () -> Unit,
    receivedApp: @Composable (uri: String) -> Unit,
) {
    val peer = peerName.ifEmpty { stringResource(R.string.link_unknown_peer) }
    val palette = LocalAppPalette.current
    when (state) {
        TransferState.Idle -> if (preparing) {
            AppCard { LoadingState(message = stringResource(R.string.transfer_preparing_app)) }
        } else {
            Button(onClick = onPickFile, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.transfer_send_button))
            }
            OutlinedButton(onClick = onPickApp, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.transfer_send_app))
            }
        }
        is TransferState.Offering -> {
            AppCard { LoadingState(message = stringResource(R.string.transfer_offering, peer, state.name)) }
            CancelTransferButton(onCancel)
        }
        is TransferState.IncomingOffer -> {
            val size = Formatter.formatShortFileSize(LocalContext.current, state.offer.size)
            val isApp = BundleFormat.isBundleName(state.offer.name)
            ActionCard(
                title = stringResource(R.string.transfer_incoming_title),
                description = if (isApp) {
                    stringResource(R.string.transfer_incoming_app_desc, peer, state.offer.name.substringBeforeLast('.'), size)
                } else {
                    stringResource(R.string.transfer_incoming_desc, peer, state.offer.name, size)
                },
                buttonLabel = stringResource(R.string.transfer_accept),
                onClick = onAccept,
            )
            OutlinedButton(onClick = onDecline, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.transfer_decline))
            }
        }
        is TransferState.Sending -> {
            ProgressCard(R.string.transfer_sending, state.progress)
            CancelTransferButton(onCancel)
        }
        is TransferState.Receiving -> {
            ProgressCard(R.string.transfer_receiving, state.progress)
            CancelTransferButton(onCancel)
        }
        is TransferState.Completed -> {
            val text = if (state.direction == Direction.SENDING) {
                stringResource(R.string.transfer_done_sent, state.name)
            } else {
                stringResource(R.string.transfer_done_received, state.savedName ?: state.name)
            }
            StatusBanner(text = text, color = palette.ok)
            val savedUri = state.savedUri
            if (state.direction == Direction.RECEIVING && savedUri != null && BundleFormat.isBundleName(state.savedName ?: state.name)) {
                receivedApp(savedUri)
            }
            Button(onClick = onAcknowledge, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.transfer_ok))
            }
        }
        is TransferState.Failed -> AppCard {
            ErrorState(
                onRetry = onAcknowledge,
                title = stringResource(R.string.transfer_failed_title),
                message = stringResource(state.error.messageRes(state.direction)),
            )
        }
    }
}

@Composable
private fun CancelTransferButton(onCancel: () -> Unit) {
    OutlinedButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.transfer_cancel))
    }
}

@Composable
private fun ProgressCard(@StringRes titleRes: Int, progress: Progress) {
    val context = LocalContext.current
    val percent = (progress.fraction * 100).toInt()
    val details = buildList {
        add(stringResource(R.string.transfer_percent, percent))
        if (progress.bytesPerSecond > 0) {
            add(stringResource(R.string.transfer_speed, Formatter.formatShortFileSize(context, progress.bytesPerSecond)))
        }
        progress.etaSeconds?.let { seconds ->
            add(
                if (seconds < 90) stringResource(R.string.transfer_eta_seconds, seconds.toInt())
                else stringResource(R.string.transfer_eta_minutes, ((seconds + 59) / 60).toInt()),
            )
        }
    }.joinToString("  ·  ")
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(titleRes, progress.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
