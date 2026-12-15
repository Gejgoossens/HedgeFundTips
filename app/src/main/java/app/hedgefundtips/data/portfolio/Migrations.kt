package app.hedgefundtips.data.portfolio

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Hand-written migrations, so a phone with an older preview keeps its positions.
 * The SQL mirrors what Room generates for the entities; Room checks the result when the database opens.
 */
object Migrations {
    /** Version 2 adds the episode tables (#4). */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `episodes` (`number` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                    "`url` TEXT NOT NULL, `titleNl` TEXT NOT NULL, `summaryNlJson` TEXT NOT NULL, " +
                    "`sha` TEXT NOT NULL, PRIMARY KEY(`number`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `episode_tickers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`episodeNumber` INTEGER NOT NULL, `position` INTEGER NOT NULL, `ticker` TEXT NOT NULL, " +
                    "`sentiment` TEXT NOT NULL, `noteNl` TEXT NOT NULL, `theme` TEXT)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_episode_tickers_episodeNumber` " +
                    "ON `episode_tickers` (`episodeNumber`)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_tickers_ticker` ON `episode_tickers` (`ticker`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `episode_sectors` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`episodeNumber` INTEGER NOT NULL, `position` INTEGER NOT NULL, `sector` TEXT NOT NULL, " +
                    "`sentiment` TEXT NOT NULL, `horizon` TEXT, `noteNl` TEXT NOT NULL)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_episode_sectors_episodeNumber` " +
                    "ON `episode_sectors` (`episodeNumber`)",
            )
        }
    }

    /** Version 3 adds the market data cache (#7). */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `quote_cache` (`symbol` TEXT NOT NULL, `price` TEXT NOT NULL, " +
                    "`previousClose` TEXT, `currency` TEXT NOT NULL, `quoteTime` INTEGER NOT NULL, " +
                    "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`symbol`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `chart_cache` (`symbol` TEXT NOT NULL, `chartRange` TEXT NOT NULL, " +
                    "`currency` TEXT NOT NULL, `pointsJson` TEXT NOT NULL, `fetchedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`symbol`, `chartRange`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `fx_cache` (`currency` TEXT NOT NULL, `eurPerUnit` TEXT NOT NULL, " +
                    "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`currency`))",
            )
        }
    }

    /** Version 4 adds the key stats and news cache (#8). */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `key_stats_cache` (`symbol` TEXT NOT NULL, `statsJson` TEXT NOT NULL, " +
                    "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`symbol`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `news_cache` (`symbol` TEXT NOT NULL, `newsJson` TEXT NOT NULL, " +
                    "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`symbol`))",
            )
        }
    }

    /**
     * Version 5 adds the optional per-mention detail (#38) and the episode's video (#40).
     * Existing rows get null until their episode changes.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `episodes` ADD COLUMN `videoUrl` TEXT")
            db.execSQL("ALTER TABLE `episode_tickers` ADD COLUMN `detailNl` TEXT")
            db.execSQL("ALTER TABLE `episode_tickers` ADD COLUMN `quote` TEXT")
            db.execSQL("ALTER TABLE `episode_tickers` ADD COLUMN `timestamp` TEXT")
        }
    }
}
