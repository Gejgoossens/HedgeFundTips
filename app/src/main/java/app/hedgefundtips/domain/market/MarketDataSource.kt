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
