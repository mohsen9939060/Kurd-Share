package app.kurdshare.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kurdshare.R
import app.kurdshare.ui.components.ActionCard
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.EmptyState
import app.kurdshare.ui.components.FeatureCard
import app.kurdshare.ui.components.ScreenScaffold
import app.kurdshare.ui.components.SectionTitle
import app.kurdshare.ui.components.Tag
import app.kurdshare.ui.theme.LocalAppPalette

/**
 * Home screen. "Nearby phones" opens discovery (step 5). Send/Receive are shown but not active yet (steps 7-8),
 * and the recent-transfers list is honestly empty until transfers exist (step 9).
 */
@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onOpenDiscovery: () -> Unit) {
    val accent = LocalAppPalette.current.accent
    ScreenScaffold(
        title = stringResource(R.string.app_name),
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        },
    ) {
        Text(
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActionCard(
            title = stringResource(R.string.home_nearby_title),
            description = stringResource(R.string.home_nearby_desc),
            buttonLabel = stringResource(R.string.home_nearby_button),
            onClick = onOpenDiscovery,
        )
        FeatureCard(
            title = stringResource(R.string.home_send_title),
            description = stringResource(R.string.home_send_desc),
            tag = { Tag(stringResource(R.string.badge_coming_soon), accent) },
        )
        FeatureCard(
            title = stringResource(R.string.home_receive_title),
            description = stringResource(R.string.home_receive_desc),
            tag = { Tag(stringResource(R.string.badge_coming_soon), accent) },
        )
        SectionTitle(stringResource(R.string.home_recent_title))
        AppCard {
            EmptyState(
                title = stringResource(R.string.empty_transfers_title),
                message = stringResource(R.string.empty_transfers_message),
            )
        }
    }
}
