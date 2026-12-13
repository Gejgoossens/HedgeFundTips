package app.hedgefundtips.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.theme.HftColors

/** Placeholder until the Today screen issue replaces it. Shows the design v3 tokens in use. */
@Composable
fun TodayPlaceholderScreen(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(HftBrushes.Background)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedBlock(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            fill = SolidColor(HftColors.Orange),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.placeholder_title), style = MaterialTheme.typography.headlineSmall)
            }
        }
        OutlinedBlock(modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.placeholder_body), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            stringResource(R.string.not_investment_advice),
            style = MaterialTheme.typography.bodySmall,
            color = HftColors.InkSoft,
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun TodayPlaceholderScreenPreview() {
    HedgeFundTipsTheme { TodayPlaceholderScreen() }
}
