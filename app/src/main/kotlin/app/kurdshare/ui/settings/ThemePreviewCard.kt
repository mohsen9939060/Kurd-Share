package app.kurdshare.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kurdshare.R
import app.kurdshare.ui.components.AppCard
import app.kurdshare.ui.components.Tag
import app.kurdshare.ui.theme.LocalAppPalette

/** Shows buttons and status tags in the current theme, so a theme can be judged at a glance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePreviewCard(modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    AppCard(modifier) {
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
                Tag(stringResource(R.string.status_ok), palette.ok)
                Tag(stringResource(R.string.status_warn), palette.warn)
                Tag(stringResource(R.string.status_error), palette.bad)
                Tag(stringResource(R.string.status_info), palette.info)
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
