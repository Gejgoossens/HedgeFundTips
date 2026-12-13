package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.theme.HftColors
import java.math.BigDecimal

/** The orange header block at the top of a screen. */
@Composable
fun HeaderBlock(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    OutlinedBlock(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        fill = SolidColor(HftColors.Orange),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

/** A plain white card with one line of text, for empty states. */
@Composable
fun EmptyCard(text: String, modifier: Modifier = Modifier) {
    OutlinedBlock(modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The blue-to-orange "Read summary" style button. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.small
    Box(
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .background(HftBrushes.BlueToOrange, shape)
            .border(2.dp, HftColors.Ink, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = HftColors.Paper)
    }
}

/** A signed EUR change in green or red, with + or − so colour is never the only signal. */
@Composable
fun SignedEurText(value: BigDecimal, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val color = when (directionOf(value)) {
        Direction.Up -> if (onDark) HftColors.UpSoft else HftColors.Up
        Direction.Down -> if (onDark) HftColors.DownSoft else HftColors.Down
        Direction.Flat -> if (onDark) HftColors.Paper else HftColors.InkSoft
    }
    Text(formatEurSigned(value), modifier, color = color, style = MaterialTheme.typography.labelLarge)
}

/** Small "TOM" badge for a holding Tom mentioned in the latest episode. */
@Composable
fun TomBadge(contentDescription: String, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.small
    Text(
        "TOM",
        modifier
            .background(HftColors.Orange, shape)
            .border(1.dp, HftColors.Ink, shape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .semantics { this.contentDescription = contentDescription },
        style = MaterialTheme.typography.labelMedium,
        color = HftColors.Ink,
    )
}

@Preview(showBackground = true)
@Composable
private fun CardsPreview() {
    HedgeFundTipsTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderBlock { Text("Header", style = MaterialTheme.typography.headlineSmall) }
            GradientButton("Read summary", onClick = {})
            SignedEurText(BigDecimal("12.3"))
            TomBadge("Mentioned by Tom")
        }
    }
}
