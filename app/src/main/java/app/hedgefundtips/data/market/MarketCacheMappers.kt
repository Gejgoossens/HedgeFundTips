package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.ChartPoint
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.MarketQuote
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.PairSerializer
import kotlinx.serialization.builtins.serializer

internal val pointsSerializer = ListSerializer(PairSerializer(Long.serializer(), String.serializer()))

internal fun Long.toInstant(): Instant = Instant.ofEpochMilli(this)

internal fun oldestFetch(fetchedAt: List<Long>): Instant? = fetchedAt.minOrNull()?.toInstant()

/** Missing, too old, or from the future (the phone's clock moved back) all count as stale. */
internal fun isStale(fetchedAt: Long?, maxAge: Duration, now: Instant): Boolean {
    if (fetchedAt == null) return true
    val age = Duration.between(Instant.ofEpochMilli(fetchedAt), now)
    return age.isNegative || age > maxAge
}

/** Reads a cache row back; null when it is corrupt (bad number, range or JSON), so it counts as a miss. */
internal fun QuoteCacheEntity.decoded(): MarketQuote? = try {
    toDomain()
} catch (ignored: IllegalArgumentException) {
    null
}

internal fun ChartCacheEntity.decoded(): ChartSeries? = try {
    toDomain()
} catch (ignored: IllegalArgumentException) {
    null
}

internal fun FxCacheEntity.decoded(): BigDecimal? = try {
    BigDecimal(eurPerUnit)
} catch (ignored: NumberFormatException) {
    null
}

internal fun MarketQuote.toEntity(now: Instant) = QuoteCacheEntity(
    symbol = symbol,
    price = price.toPlainString(),
    previousClose = previousClose?.toPlainString(),
    currency = currency,
    quoteTime = time.toEpochMilli(),
    fetchedAt = now.toEpochMilli(),
)

internal fun QuoteCacheEntity.toDomain() = MarketQuote(
    symbol = symbol,
    price = BigDecimal(price),
    previousClose = previousClose?.let(::BigDecimal),
    currency = currency,
    time = Instant.ofEpochMilli(quoteTime),
)

internal fun ChartSeries.toEntity(now: Instant) = ChartCacheEntity(
    symbol = symbol,
    chartRange = range.name,
    currency = currency,
    pointsJson = YahooJson.encodeToString(
        pointsSerializer,
        points.map { it.time.epochSecond to it.close.toPlainString() },
    ),
    fetchedAt = now.toEpochMilli(),
)

internal fun ChartCacheEntity.toDomain() = ChartSeries(
    symbol = symbol,
    range = ChartRange.valueOf(chartRange),
    currency = currency,
    points = YahooJson.decodeFromString(pointsSerializer, pointsJson).map { (time, close) ->
        ChartPoint(Instant.ofEpochSecond(time), BigDecimal(close))
    },
)
