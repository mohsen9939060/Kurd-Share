package app.kurdshare.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kurdshare.R
import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.settings.AppearanceCard
import app.kurdshare.ui.theme.LocalAppPalette
import app.kurdshare.ui.theme.ThemeId

/**
 * Temporary home screen for the design-system step: shows the appearance chooser
 * and a preview of the current theme. The real home screen comes in step 3.
 */
@Composable
fun HomeScreen(
    selectedTheme: ThemeId,
    onThemeSelected: (ThemeId) -> Unit,
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.home_placeholder),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppearanceCard(
            selectedTheme = selectedTheme,
            onThemeSelected = onThemeSelected,
            selectedLanguage = selectedLanguage,
            onLanguageSelected = onLanguageSelected,
        )
        PreviewCard()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewCard() {
    val palette = LocalAppPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.preview_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(stringResource(R.string.status_ok), palette.ok)
                StatusChip(stringResource(R.string.status_warn), palette.warn)
                StatusChip(stringResource(R.string.status_error), palette.bad)
                StatusChip(stringResource(R.string.status_info), palette.info)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {}, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.btn_primary_sample))
                }
                OutlinedButton(onClick = {}, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.btn_secondary_sample))
                }
            }
        }
    }
}

/** Small colored label; the tint is the text color at low alpha, so contrast stays high. */
@Composable
private fun StatusChip(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .heightIn(min = 32.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
