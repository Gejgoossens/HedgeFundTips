package app.hedgefundtips.data.market

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MarketCacheDao {
    @Query("SELECT * FROM quote_cache WHERE symbol IN (:symbols)")
    suspend fun quotes(symbols: List<String>): List<QuoteCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuotes(quotes: List<QuoteCacheEntity>)

    @Query("SELECT * FROM chart_cache WHERE symbol = :symbol AND chartRange = :chartRange")
    suspend fun chart(symbol: String, chartRange: String): ChartCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChart(chart: ChartCacheEntity)

    @Query("SELECT * FROM fx_cache WHERE currency IN (:currencies)")
    suspend fun fx(currencies: List<String>): List<FxCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFx(rates: List<FxCacheEntity>)

    @Query("SELECT * FROM key_stats_cache WHERE symbol = :symbol")
    suspend fun keyStats(symbol: String): KeyStatsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKeyStats(stats: KeyStatsCacheEntity)

    @Query("SELECT * FROM news_cache WHERE symbol = :symbol")
    suspend fun news(symbol: String): NewsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNews(news: NewsCacheEntity)
}
