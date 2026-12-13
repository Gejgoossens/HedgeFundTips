package app.hedgefundtips.domain.market

import java.math.BigDecimal
import java.time.Instant

/**
 * Where prices come from (ADR 0005). Only symbols and search text go out, never quantities or values.
 * Implementations throw [MarketDataException] for any failure (HTTP error, rate limit, unreadable response).
 */
interface MarketDataSource {
    suspend fun search(query: String): List<Instrument>

    suspend fun quotes(symbols: List<String>): List<MarketQuote>

    suspend fun chart(symbol: String, range: ChartRange): ChartSeries

    /** How many units of [to] one unit of [from] buys. */
    suspend fun fxRate(from: String, to: String): FxQuote

    /** Fields the source doesn't have for this symbol (an ETF has no P/E or sector) are null. */
    suspend fun keyStats(symbol: String): KeyStats

    /** Recent news about [symbol], newest first. */
    suspend fun news(symbol: String): List<NewsItem>
}

/** [rateLimited]: the source asked us to slow down; callers should stop asking for now. */
class MarketDataException(
    message: String,
    cause: Throwable? = null,
    val rateLimited: Boolean = false,
) : Exception(message, cause)

enum class InstrumentType { STOCK, ETF, OTHER }

data class Instrument(
    val symbol: String,
    val name: String,
    val exchange: String,
    val type: InstrumentType,
)

/** [currency] as quoted, may be pence (GBp). [time] is the market time of [price]. */
data class MarketQuote(
    val symbol: String,
    val price: BigDecimal,
    val previousClose: BigDecimal?,
    val currency: String,
    val time: Instant,
)

enum class ChartRange { DAY, WEEK, MONTH, YEAR, MAX }

data class ChartPoint(val time: Instant, val close: BigDecimal)

data class ChartSeries(
    val symbol: String,
    val range: ChartRange,
    val currency: String,
    val points: List<ChartPoint>,
)

data class FxQuote(val from: String, val to: String, val rate: BigDecimal, val time: Instant)

/**
 * [dividendYield] is a fraction (0.0123 = 1.23 %). [currency] is the currency of [marketCap], [low52] and [high52].
 * [sector] and [industry] are the source's own names; see [Sectors] for the names the pipeline uses.
 * [nextEarnings] is the earliest earnings date the source lists; right after a report it can be in the past,
 * so screens compare it with the clock and hide a past date.
 */
data class KeyStats(
    val symbol: String,
    val currency: String? = null,
    val marketCap: BigDecimal? = null,
    val peRatio: BigDecimal? = null,
    val dividendYield: BigDecimal? = null,
    val low52: BigDecimal? = null,
    val high52: BigDecimal? = null,
    val nextEarnings: Instant? = null,
    val sector: String? = null,
    val industry: String? = null,
)

/** [link] opens in the browser; the app never fetches the article itself. */
data class NewsItem(val title: String, val publisher: String, val time: Instant, val link: String)
