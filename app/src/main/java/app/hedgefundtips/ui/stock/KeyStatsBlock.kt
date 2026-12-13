package app.hedgefundtips.ui.stock

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hedgefundtips.R
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.ui.components.formatCompact
import app.hedgefundtips.ui.components.formatDecimal
import app.hedgefundtips.ui.components.formatMoney
import java.math.BigDecimal
import java.time.LocalDate

private val HUNDRED = BigDecimal(100)

/** Key stats from #8. A field the source doesn't have (an ETF has no P/E) is left out, not shown as empty. */
@Composable
internal fun KeyStatsBlock(stats: KeyStats, earningsDate: LocalDate?) {
    Block(stringResource(R.string.stock_key_stats)) {
        stats.marketCap?.let { LabelValue(stringResource(R.string.stat_market_cap), formatCompact(it, stats.currency)) }
        stats.peRatio?.let { LabelValue(stringResource(R.string.stat_pe), formatDecimal(it, 1)) }
        stats.dividendYield?.let {
            LabelValue(stringResource(R.string.stat_dividend), formatDecimal(it.multiply(HUNDRED), 2) + "%")
        }
        val low = stats.low52
        val high = stats.high52
        if (low != null && high != null) {
            val currency = stats.currency.orEmpty()
            val range = if (currency.isEmpty()) {
                formatDecimal(low) + " – " + formatDecimal(high)
            } else {
                formatMoney(low, currency) + " – " + formatMoney(high, currency)
            }
            LabelValue(stringResource(R.string.stat_range_52w), range)
        }
        earningsDate?.let { LabelValue(stringResource(R.string.stat_next_earnings), it.format(stockDateFormat)) }
        stats.sector?.let { LabelValue(stringResource(R.string.stat_sector), it) }
        stats.industry?.let { LabelValue(stringResource(R.string.stat_industry), it) }
    }
}

/** False when the source had none of the fields the block shows; then the block is left out. */
internal fun KeyStats.hasAnyShown(): Boolean =
    listOf(marketCap, peRatio, dividendYield, low52?.takeIf { high52 != null }, nextEarnings, sector, industry)
        .any { it != null }
