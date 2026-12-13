package app.hedgefundtips.data.market

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Decimals are stored as exact text. Times are epoch milliseconds. */
@Entity(tableName = "quote_cache")
data class QuoteCacheEntity(
    @PrimaryKey val symbol: String,
    val price: String,
    val previousClose: String?,
    val currency: String,
    val quoteTime: Long,
    val fetchedAt: Long,
)

@Entity(tableName = "chart_cache", primaryKeys = ["symbol", "chartRange"])
data class ChartCacheEntity(
    val symbol: String,
    val chartRange: String,
    val currency: String,
    /** JSON array of [epochSeconds, "close"] pairs. */
    val pointsJson: String,
    val fetchedAt: Long,
)

/** EUR per one unit of [currency]. */
@Entity(tableName = "fx_cache")
data class FxCacheEntity(
    @PrimaryKey val currency: String,
    val eurPerUnit: String,
    val fetchedAt: Long,
)

/** Key stats as JSON (see [KeyStatsCacheDto]); about a day old at most. */
@Entity(tableName = "key_stats_cache")
data class KeyStatsCacheEntity(
    @PrimaryKey val symbol: String,
    val statsJson: String,
    val fetchedAt: Long,
)

/** Recent news as a JSON list (see [NewsCacheDto]); about an hour old at most. */
@Entity(tableName = "news_cache")
data class NewsCacheEntity(
    @PrimaryKey val symbol: String,
    val newsJson: String,
    val fetchedAt: Long,
)
