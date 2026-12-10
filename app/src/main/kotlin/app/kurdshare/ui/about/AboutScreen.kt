package app.kurdshare.ui.about

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kurdshare.BuildConfig
import app.kurdshare.R
import app.kurdshare.ui.components.FeatureCard
import app.kurdshare.ui.components.ScreenScaffold

@Composable
fun AboutScreen(onBack: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.about_title), onBack = onBack) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.about_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FeatureCard(
            title = stringResource(R.string.about_privacy_title),
            description = stringResource(R.string.about_privacy_text),
        )
        FeatureCard(
            title = stringResource(R.string.about_licenses_title),
            description = stringResource(R.string.about_licenses_text),
        )
    }
}
