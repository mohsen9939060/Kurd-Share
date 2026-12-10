package app.kurdshare.ui.dev

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.kurdshare.R
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.EmptyState
import app.kurdshare.ui.components.ErrorState
import app.kurdshare.ui.components.LoadingState
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.SectionTitle

/**
 * Developer screen: shows the three shared states (loading / empty / error) in the current theme,
 * so they can be checked in every theme and with a screen reader. It moves under Diagnostics in step 4.
 */
@Composable
fun StatesPreviewScreen(onBack: () -> Unit) {
    var retries by rememberSaveable { mutableIntStateOf(0) }
    ScreenScaffold(title = stringResource(R.string.states_title), onBack = onBack) {
        SectionTitle(stringResource(R.string.states_loading_label))
        AppCard { LoadingState() }

        SectionTitle(stringResource(R.string.states_empty_label))
        AppCard {
            EmptyState(
                title = stringResource(R.string.empty_transfers_title),
                message = stringResource(R.string.empty_transfers_message),
            )
        }

        SectionTitle(stringResource(R.string.states_error_label))
        AppCard { ErrorState(onRetry = { retries += 1 }) }
        if (retries > 0) {
            Text(
                text = stringResource(R.string.states_retry_count, retries),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
