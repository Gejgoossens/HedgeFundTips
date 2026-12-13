package app.hedgefundtips.ui.placeholder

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
import app.hedgefundtips.ui.theme.HftColors

/** Stand-in for a screen a later issue fills in (#11, #12, #13). Shows [title] in the orange header block. */
@Composable
fun PlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedBlock(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            fill = SolidColor(HftColors.Orange),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = HftColors.Ink)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink)
            }
        }
        OutlinedBlock(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.placeholder_body),
                style = MaterialTheme.typography.bodyLarge,
                color = HftColors.Ink,
            )
        }
        action?.invoke()
        Text(
            stringResource(R.string.not_investment_advice),
            style = MaterialTheme.typography.bodySmall,
            color = HftColors.InkSoft,
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PlaceholderScreenPreview() {
    HedgeFundTipsTheme { PlaceholderScreen(title = "Today") }
}
