package app.hedgefundtips.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.theme.HftColors

/** A coloured stat tile (orange, purple or teal gradient): a big [value] over a small [label]. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, fill: Brush = HftBrushes.OrangeTile) {
    OutlinedBlock(modifier, shape = MaterialTheme.shapes.medium, fill = fill) {
        Column(Modifier.widthIn(min = 72.dp)) {
            Text(value, style = MaterialTheme.typography.displaySmall, color = HftColors.Ink)
            Text(label, style = MaterialTheme.typography.labelMedium, color = HftColors.Ink)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatTilePreview() {
    HedgeFundTipsTheme {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("3", "Mentioned", fill = HftBrushes.OrangeTile)
            StatTile("12", "Stocks", fill = HftBrushes.PurpleTile)
            StatTile("5", "ETFs", fill = HftBrushes.TealTile)
        }
    }
}
