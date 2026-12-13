package app.hedgefundtips.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors

/** Small settings screen, reachable from Today. For now only the headwind alert switch (#15). */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onHeadwindAlertsChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text("← " + stringResource(R.string.back), color = HftColors.Ink)
        }
        HeaderBlock {
            Text(
                stringResource(R.string.settings),
                style = MaterialTheme.typography.headlineSmall,
                color = HftColors.Ink,
            )
        }
        OutlinedBlock(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_headwind_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_headwind_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = HftColors.InkSoft,
                    )
                }
                val checked = state.headwindAlerts
                Switch(
                    checked = checked ?: true,
                    onCheckedChange = onHeadwindAlertsChange,
                    enabled = checked != null,
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SettingsScreenPreview() {
    HedgeFundTipsTheme {
        SettingsScreen(
            SettingsUiState(headwindAlerts = true),
            onHeadwindAlertsChange = {},
            onBack = {},
        )
    }
}
