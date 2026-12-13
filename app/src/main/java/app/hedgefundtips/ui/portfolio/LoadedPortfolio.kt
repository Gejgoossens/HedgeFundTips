package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.PortfolioMaths
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.Quote
import app.hedgefundtips.ui.today.MarketSnapshot

/** [fx] also serves the portfolio chart, so it is fetched once. */
data class LoadedPortfolio(val snapshot: MarketSnapshot, val fx: FxRates)

/**
 * Prices and FX for [positions], valued in EUR. Only tickers go to the market repository (ADR 0004).
 * [forceRefresh] ignores the cache age (pull to refresh); offline still gives the cached values with the error.
 */
suspend fun loadPortfolio(
    market: MarketRepository,
    positions: List<Position>,
    forceRefresh: Boolean = false,
): LoadedPortfolio {
    if (positions.isEmpty()) return LoadedPortfolio(MarketSnapshot(), FxRates(emptyMap()))
    val quotes = market.quotes(positions.map { it.ticker }, forceRefresh)
    val currencies = positions.map { it.currency }.toSet() + quotes.value.values.map { it.currency }
    val fx = market.eurRates(currencies, forceRefresh)
    val portfolio = PortfolioMaths.portfolio(
        positions,
        quotes.value.mapValues { (_, q) -> Quote(q.price, q.previousClose, q.currency) },
        fx.value,
    )
    return LoadedPortfolio(MarketSnapshot(portfolio, quotes.fetchedAt, quotes.error ?: fx.error), fx.value)
}
