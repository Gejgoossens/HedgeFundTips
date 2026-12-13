package app.hedgefundtips.domain.market

import app.hedgefundtips.domain.portfolio.FxRates
import java.time.Instant

/**
 * Market data with an offline cache. Fresh data is fetched when the cache is older than its max age;
 * when fetching fails the cached value is returned with its [Cached.fetchedAt] and the [Cached.error].
 */
interface MarketRepository {
    suspend fun quotes(symbols: List<String>, forceRefresh: Boolean = false): Cached<Map<String, MarketQuote>>

    /** Null value when there is neither a cache nor a successful fetch. */
    suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?>

    /** EUR per unit for each currency (pence normalised to GBP), ready for portfolio maths. */
    suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean = false): Cached<FxRates>

    /** Null value when there is neither a cache nor a successful fetch. */
    suspend fun keyStats(symbol: String): Cached<KeyStats?>

    /** Empty when there is neither a cache nor a successful fetch. */
    suspend fun news(symbol: String): Cached<List<NewsItem>>

    /** Search is never cached. */
    suspend fun search(query: String): Result<List<Instrument>>
}

/** [fetchedAt]: oldest fetch time of the data shown, null when nothing is known. [error]: why a refresh failed. */
data class Cached<T>(val value: T, val fetchedAt: Instant?, val error: String? = null)
