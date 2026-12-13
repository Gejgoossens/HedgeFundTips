@file:Suppress("MatchingDeclarationName")

package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.domain.portfolio.PortfolioTotals
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.theme.HftColors
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One holding in a list (Today, Portfolio). Amounts in EUR; null when there is no price. */
data class HoldingRow(
    val id: Long,
    val ticker: String,
    val name: String,
    val value: BigDecimal?,
    val dayChange: BigDecimal?,
    val returnPercent: BigDecimal?,
    val mentionedByTom: Boolean,
)

private val timeFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)

/** Day change and total return of the whole portfolio, in EUR and percent. */
@Composable
fun PortfolioTotalsRow(totals: PortfolioTotals) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text(
                stringResource(R.string.day_change),
                style = MaterialTheme.typography.labelMedium,
                color = HftColors.Ink,
            )
            SignedEurText(totals.dayChange)
            totals.dayChangePercent?.let { GainLossText(it, suffix = "%") }
        }
        Column {
            Text(
                stringResource(R.string.total_return),
                style = MaterialTheme.typography.labelMedium,
                color = HftColors.Ink,
            )
            SignedEurText(totals.returnAbsolute)
            totals.returnPercent?.let { GainLossText(it, suffix = "%") }
        }
    }
}

@Composable
fun PricesLine(pricesAt: Instant?, stale: Boolean, noPriceCount: Int) {
    val parts = buildList {
        if (pricesAt != null) {
            add(stringResource(R.string.prices_at, pricesAt.atZone(ZoneId.systemDefault()).format(timeFormat)))
        }
        if (stale) add(stringResource(R.string.prices_stale))
        if (noPriceCount > 0) add(stringResource(R.string.no_price_count, noPriceCount))
    }
    if (parts.isNotEmpty()) {
        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = HftColors.Ink)
    }
}

@Composable
fun HoldingCard(row: HoldingRow, onOpenStock: (String) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenStock(row.ticker) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TickerTile(row.ticker)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.ticker, style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
                    if (row.mentionedByTom) {
                        Spacer(Modifier.width(8.dp))
                        TomBadge(stringResource(R.string.tile_mentioned))
                    }
                }
                Text(row.name, style = MaterialTheme.typography.bodySmall, color = HftColors.InkSoft)
            }
            Column(horizontalAlignment = Alignment.End) {
                val value = row.value
                if (value == null) {
                    Text(stringResource(R.string.no_price), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(formatEur(value), style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
                    row.dayChange?.let { SignedEurText(it) }
                    row.returnPercent?.let { GainLossText(it, suffix = "%") }
                }
            }
        }
    }
}

private val tileBrushes = listOf(HftBrushes.OrangeTile, HftBrushes.PurpleTile, HftBrushes.TealTile)

/** A small coloured tile with the ticker's first letters; the colour stays the same for a ticker. */
@Composable
fun TickerTile(ticker: String, modifier: Modifier = Modifier) {
    val brush = tileBrushes[Math.floorMod(ticker.hashCode(), tileBrushes.size)]
    Box(
        modifier
            .size(40.dp)
            .background(brush, MaterialTheme.shapes.small)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            ticker.filter { it.isLetterOrDigit() }.take(2).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = HftColors.Ink,
        )
    }
}
