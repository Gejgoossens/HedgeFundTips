package app.hedgefundtips.data.market

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.market.MarketRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Hook for the background job (#5): refreshes quotes and FX rates for the tickers the owner holds.
 * Only the tickers go out; quantities and prices paid stay on the phone (ADR 0004).
 * Returns true when everything refreshed without errors.
 */
class HeldMarketDataRefresher @Inject constructor(
    private val positions: PositionRepository,
    private val market: MarketRepository,
) {
    suspend fun refresh(): Boolean {
        val held = positions.observePositions().first()
        if (held.isEmpty()) return true
        val quotes = market.quotes(held.map { it.ticker }, forceRefresh = true)
        val currencies = held.map { it.currency }.toSet() + quotes.value.values.map { it.currency }
        val fx = market.eurRates(currencies, forceRefresh = true)
        return quotes.error == null && fx.error == null
    }
}
