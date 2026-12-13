package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.NewsItem
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

/** Cache form of [KeyStats]: decimals as exact text, times as epoch seconds. */
@Serializable
internal data class KeyStatsCacheDto(
    val currency: String? = null,
    val marketCap: String? = null,
    val peRatio: String? = null,
    val dividendYield: String? = null,
    val low52: String? = null,
    val high52: String? = null,
    val nextEarnings: Long? = null,
    val sector: String? = null,
    val industry: String? = null,
)

/** Cache form of [NewsItem]. */
@Serializable
internal data class NewsCacheDto(val title: String, val publisher: String, val time: Long, val link: String)

private val newsListSerializer = ListSerializer(NewsCacheDto.serializer())

internal fun KeyStats.toEntity(now: Instant) = KeyStatsCacheEntity(
    symbol = symbol,
    statsJson = YahooJson.encodeToString(
        KeyStatsCacheDto.serializer(),
        KeyStatsCacheDto(
            currency = currency,
            marketCap = marketCap?.toPlainString(),
            peRatio = peRatio?.toPlainString(),
            dividendYield = dividendYield?.toPlainString(),
            low52 = low52?.toPlainString(),
            high52 = high52?.toPlainString(),
            nextEarnings = nextEarnings?.epochSecond,
            sector = sector,
            industry = industry,
        ),
    ),
    fetchedAt = now.toEpochMilli(),
)

/** Null when the row is corrupt, so it counts as a cache miss. */
internal fun KeyStatsCacheEntity.decoded(): KeyStats? = try {
    val dto = YahooJson.decodeFromString(KeyStatsCacheDto.serializer(), statsJson)
    KeyStats(
        symbol = symbol,
        currency = dto.currency,
        marketCap = dto.marketCap?.let(::BigDecimal),
        peRatio = dto.peRatio?.let(::BigDecimal),
        dividendYield = dto.dividendYield?.let(::BigDecimal),
        low52 = dto.low52?.let(::BigDecimal),
        high52 = dto.high52?.let(::BigDecimal),
        nextEarnings = dto.nextEarnings?.let(Instant::ofEpochSecond),
        sector = dto.sector,
        industry = dto.industry,
    )
} catch (ignored: IllegalArgumentException) {
    // SerializationException and NumberFormatException are both IllegalArgumentExceptions.
    null
}

internal fun newsEntity(symbol: String, news: List<NewsItem>, now: Instant) = NewsCacheEntity(
    symbol = symbol,
    newsJson = YahooJson.encodeToString(
        newsListSerializer,
        news.map { NewsCacheDto(it.title, it.publisher, it.time.epochSecond, it.link) },
    ),
    fetchedAt = now.toEpochMilli(),
)

internal fun NewsCacheEntity.decoded(): List<NewsItem>? = try {
    YahooJson.decodeFromString(newsListSerializer, newsJson).map {
        NewsItem(it.title, it.publisher, Instant.ofEpochSecond(it.time), it.link)
    }
} catch (ignored: SerializationException) {
    null
}
