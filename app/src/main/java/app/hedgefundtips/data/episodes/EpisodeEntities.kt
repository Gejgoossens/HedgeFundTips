package app.hedgefundtips.data.episodes

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "episodes")
data class EpisodeEntity(
    @PrimaryKey val number: Int,
    /** ISO date, e.g. 2026-12-11. */
    val date: String,
    val url: String,
    val titleNl: String,
    /** Summary points as a JSON array of strings. */
    val summaryNlJson: String,
    /** Content hash from index.json; a different hash means the file changed. */
    val sha: String,
    /** The episode on YouTube (#40), added in database version 5. */
    val videoUrl: String? = null,
)

@Entity(tableName = "episode_tickers", indices = [Index("episodeNumber"), Index("ticker")])
data class EpisodeTickerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeNumber: Int,
    /** Order within the episode. */
    val position: Int,
    val ticker: String,
    val sentiment: String,
    val noteNl: String,
    val theme: String?,
    /** Optional detail (#38), added in database version 5. */
    val detailNl: String? = null,
    val quote: String? = null,
    val timestamp: String? = null,
)

@Entity(tableName = "episode_sectors", indices = [Index("episodeNumber")])
data class EpisodeSectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeNumber: Int,
    val position: Int,
    val sector: String,
    val sentiment: String,
    val horizon: String?,
    val noteNl: String,
)

data class EpisodeWithDetails(
    @Embedded val episode: EpisodeEntity,
    @Relation(parentColumn = "number", entityColumn = "episodeNumber")
    val tickers: List<EpisodeTickerEntity>,
    @Relation(parentColumn = "number", entityColumn = "episodeNumber")
    val sectors: List<EpisodeSectorEntity>,
)

data class EpisodeShaRow(val number: Int, val sha: String)
