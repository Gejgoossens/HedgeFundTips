package app.hedgefundtips.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import java.math.BigDecimal

/** A change shown with its sign (+ or −) and green/red, so colour is never the only signal. */
@Composable
fun GainLossText(
    value: BigDecimal,
    modifier: Modifier = Modifier,
    suffix: String = "",
    decimals: Int = 2,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val color = when (directionOf(value, decimals)) {
        Direction.Up -> HftColors.Up
        Direction.Down -> HftColors.Down
        Direction.Flat -> HftColors.InkSoft
    }
    Text(
        formatSigned(value, decimals, suffix),
        modifier,
        color = color,
        style = style.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Preview(showBackground = true)
@Composable
private fun GainLossTextPreview() {
    HedgeFundTipsTheme {
        androidx.compose.foundation.layout.Column {
            GainLossText(BigDecimal("1.254"), suffix = "%")
            GainLossText(BigDecimal("-0.4"), suffix = "%")
            GainLossText(BigDecimal.ZERO, suffix = "%")
        }
    }
}
