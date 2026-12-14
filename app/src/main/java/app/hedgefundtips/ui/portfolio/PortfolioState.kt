package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.HoldingMentions
import app.hedgefundtips.domain.portfolio.PortfolioTotals
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionResult
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.today.MarketSnapshot
import java.math.BigDecimal
import java.time.Instant

enum class HoldingFilter { All, Stocks, Etfs }

/** Everything the Portfolio tab shows. Amounts in EUR. Nothing is hidden yet (hide-amounts is phase 3). */
data class PortfolioUiState(
    val hasPositions: Boolean = false,
    val totals: PortfolioTotals? = null,
    val pricesAt: Instant? = null,
    val pricesStale: Boolean = false,
    val filter: HoldingFilter = HoldingFilter.All,
    val stocks: List<HoldingRow> = emptyList(),
    val etfs: List<HoldingRow> = emptyList(),
    val refreshing: Boolean = false,
    val view: PortfolioView = PortfolioView.Positions,
    val overview: OverviewUiState = OverviewUiState(),
) {
    val showStocks: Boolean get() = filter != HoldingFilter.Etfs && stocks.isNotEmpty()
    val showEtfs: Boolean get() = filter != HoldingFilter.Stocks && etfs.isNotEmpty()
}

/** Pure mapping, like Today's: holdings by value (largest first), split into stocks and ETFs. */
fun portfolioState(
    positions: List<Position>,
    latest: Episode?,
    market: MarketSnapshot,
    filter: HoldingFilter,
    refreshing: Boolean,
): PortfolioUiState {
    val mentionedIds = latest?.let { HoldingMentions.mentioned(it, positions) }.orEmpty().map { it.position.id }.toSet()
    val results = market.portfolio?.results.orEmpty().associateBy { it.position.id }
    val rows = positions.map { position ->
        val valuation = (results[position.id] as? PositionResult.Valued)?.valuation
        position.type to HoldingRow(
            id = position.id,
            ticker = position.ticker,
            name = position.name,
            value = valuation?.value,
            dayChange = valuation?.dayChange,
            returnPercent = valuation?.returnPercent,
            mentionedByTom = position.id in mentionedIds,
        )
    }.sortedByDescending { it.second.value ?: BigDecimal.ZERO }
    return PortfolioUiState(
        hasPositions = positions.isNotEmpty(),
        // Only totals for exactly the holdings listed: right after an add or delete the old totals are hidden
        // until the reload for the new set finishes, so the header never disagrees with the rows.
        totals = market.portfolio?.takeIf { p ->
            positions.isNotEmpty() && p.results.map { it.position.id }.toSet() == positions.map { it.id }.toSet()
        }?.totals,
        pricesAt = market.pricesAt,
        pricesStale = market.error != null,
        filter = filter,
        stocks = rows.filter { it.first == PositionType.STOCK }.map { it.second },
        etfs = rows.filter { it.first == PositionType.ETF }.map { it.second },
        refreshing = refreshing,
    )
}
