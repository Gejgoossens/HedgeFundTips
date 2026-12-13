package app.hedgefundtips.data.episodes

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EpisodeDao {
    @Transaction
    @Query("SELECT * FROM episodes ORDER BY number DESC")
    abstract fun observeAll(): Flow<List<EpisodeWithDetails>>

    @Transaction
    @Query("SELECT * FROM episodes WHERE number = :number")
    abstract fun observe(number: Int): Flow<EpisodeWithDetails?>

    @Query("SELECT number, sha FROM episodes")
    abstract suspend fun shas(): List<EpisodeShaRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertEpisode(episode: EpisodeEntity)

    @Insert
    abstract suspend fun insertTickers(tickers: List<EpisodeTickerEntity>)

    @Insert
    abstract suspend fun insertSectors(sectors: List<EpisodeSectorEntity>)

    @Query("DELETE FROM episode_tickers WHERE episodeNumber = :number")
    abstract suspend fun deleteTickers(number: Int)

    @Query("DELETE FROM episode_sectors WHERE episodeNumber = :number")
    abstract suspend fun deleteSectors(number: Int)

    /** Stores one episode with its tickers and sectors, replacing any earlier version, in one transaction. */
    @Transaction
    open suspend fun upsert(
        episode: EpisodeEntity,
        tickers: List<EpisodeTickerEntity>,
        sectors: List<EpisodeSectorEntity>,
    ) {
        deleteTickers(episode.number)
        deleteSectors(episode.number)
        insertEpisode(episode)
        insertTickers(tickers)
        insertSectors(sectors)
    }
}
