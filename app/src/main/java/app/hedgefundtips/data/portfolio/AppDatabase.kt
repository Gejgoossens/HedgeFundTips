package app.hedgefundtips.data.portfolio

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.hedgefundtips.data.episodes.EpisodeDao
import app.hedgefundtips.data.episodes.EpisodeEntity
import app.hedgefundtips.data.episodes.EpisodeSectorEntity
import app.hedgefundtips.data.episodes.EpisodeTickerEntity
import app.hedgefundtips.data.market.ChartCacheEntity
import app.hedgefundtips.data.market.FxCacheEntity
import app.hedgefundtips.data.market.KeyStatsCacheEntity
import app.hedgefundtips.data.market.MarketCacheDao
import app.hedgefundtips.data.market.NewsCacheEntity
import app.hedgefundtips.data.market.QuoteCacheEntity

/** The app's single database. Schemas are exported to app/schemas/; migrations are in [Migrations]. */
@Database(
    entities = [
        PositionEntity::class,
        EpisodeEntity::class,
        EpisodeTickerEntity::class,
        EpisodeSectorEntity::class,
        QuoteCacheEntity::class,
        ChartCacheEntity::class,
        FxCacheEntity::class,
        KeyStatsCacheEntity::class,
        NewsCacheEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun positionDao(): PositionDao

    abstract fun episodeDao(): EpisodeDao

    abstract fun marketCacheDao(): MarketCacheDao
}
