@file:Suppress("MatchingDeclarationName")

package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors

enum class ChartRange(val label: String) {
    Day("1D"),
    Week("1W"),
    Month("1M"),
    Year("1Y"),
    Max("Max"),
}

/** Chart range chips; the selected one is blue with white text. Each chip is at least 48dp tall. */
@Composable
fun RangeChips(selected: ChartRange, onSelect: (ChartRange) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ChartRange.entries.forEach { range ->
            val isSelected = range == selected
            Box(
                Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(range) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    range.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) HftColors.Paper else HftColors.Ink,
                    modifier = Modifier
                        .background(
                            if (isSelected) HftColors.BlueInk else HftColors.BlueSoft,
                            MaterialTheme.shapes.small,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RangeChipsPreview() {
    HedgeFundTipsTheme {
        var selected by remember { mutableStateOf(ChartRange.Month) }
        RangeChips(selected, { selected = it })
    }
}
