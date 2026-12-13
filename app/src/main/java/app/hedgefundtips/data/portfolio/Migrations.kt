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

    val ALL = arrayOf(MIGRATION_1_2)
}
