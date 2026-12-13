package app.hedgefundtips.data.portfolio

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.hedgefundtips.data.episodes.EpisodeDao
import app.hedgefundtips.data.episodes.EpisodeEntity
import app.hedgefundtips.data.episodes.EpisodeSectorEntity
import app.hedgefundtips.data.episodes.EpisodeTickerEntity

/** The app's single database. Schemas are exported to app/schemas/; new tables use auto-migrations. */
@Database(
    entities = [
        PositionEntity::class,
        EpisodeEntity::class,
        EpisodeTickerEntity::class,
        EpisodeSectorEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun positionDao(): PositionDao

    abstract fun episodeDao(): EpisodeDao
}
