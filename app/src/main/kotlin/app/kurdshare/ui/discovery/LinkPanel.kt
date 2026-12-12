package app.kurdshare.ui.discovery

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kurdshare.R
import app.kurdshare.core.pairing.LinkError
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.ErrorState
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.StatusBanner
import app.kurdshare.ui.theme.LocalAppPalette

@StringRes
private fun LinkError.messageRes(): Int = when (this) {
    LinkError.BUSY -> R.string.link_err_busy
    LinkError.UNSUPPORTED -> R.string.link_err_unsupported
    LinkError.PERMISSION -> R.string.link_err_permission
    LinkError.CONNECT_FAILED -> R.string.link_err_connect_failed
    LinkError.TIMEOUT -> R.string.link_err_timeout
    LinkError.NETWORK -> R.string.link_err_network
    LinkError.PROTOCOL -> R.string.link_err_protocol
    LinkError.CRYPTO -> R.string.link_err_crypto
    LinkError.UNSUPPORTED_VERSION -> R.string.link_err_version
    LinkError.REJECTED_BY_ME -> R.string.link_err_rejected_me
    LinkError.REJECTED_BY_PEER -> R.string.link_err_rejected_peer
    LinkError.DISCONNECTED -> R.string.link_err_disconnected
}

/** Shows one step of the connection: waiting, securing, comparing the code, connected, or failed. */
@Composable
fun LinkPanel(
    state: LinkState,
    onCodeAnswer: (matches: Boolean) -> Unit,
    onCancel: () -> Unit,
    onDismissError: () -> Unit,
) {
    when (state) {
        LinkState.Idle -> Unit
        is LinkState.Connecting -> {
            AppCard { LoadingState(message = stringResource(R.string.link_connecting, peerLabel(state.peerName))) }
            Hint(R.string.link_connecting_hint)
            CancelButton(onCancel)
        }
        is LinkState.Securing -> {
            AppCard { LoadingState(message = stringResource(R.string.link_securing)) }
            CancelButton(onCancel)
        }
        is LinkState.AwaitingConfirmation -> CodeCard(state.code, onCodeAnswer)
        is LinkState.WaitingForPeer -> {
            AppCard { LoadingState(message = stringResource(R.string.link_waiting_peer, peerLabel(state.peerName))) }
            CancelButton(onCancel)
        }
        is LinkState.Connected -> {
            StatusBanner(
                text = stringResource(R.string.link_connected, peerLabel(state.peerName)),
                color = LocalAppPalette.current.ok,
            )
            Hint(R.string.link_connected_hint)
            OutlinedButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.link_disconnect))
            }
        }
        is LinkState.Failed -> AppCard {
            ErrorState(
                onRetry = onDismissError,
                title = stringResource(R.string.link_failed_title),
                message = stringResource(state.error.messageRes()),
            )
        }
    }
}

@Composable
private fun peerLabel(name: String): String = name.ifEmpty { stringResource(R.string.link_unknown_peer) }

@Composable
private fun Hint(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CancelButton(onCancel: () -> Unit) {
    OutlinedButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.link_cancel))
    }
}

@Composable
private fun CodeCard(code: String, onAnswer: (Boolean) -> Unit) {
    AppCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.link_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.link_confirm_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            // Digits are always shown left-to-right, and read out digit by digit.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 10.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { contentDescription = code.toList().joinToString(" ") },
                )
            }
            Button(onClick = { onAnswer(true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.link_codes_match))
            }
            OutlinedButton(onClick = { onAnswer(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.link_codes_differ))
            }
        }
    }
}
