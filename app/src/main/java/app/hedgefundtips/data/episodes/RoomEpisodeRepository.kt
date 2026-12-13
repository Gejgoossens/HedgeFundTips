package app.hedgefundtips.data.episodes

import android.database.SQLException
import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.SyncResult
import java.io.IOException
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomEpisodeRepository @Inject constructor(
    private val dao: EpisodeDao,
    private val remote: EpisodeRemote,
) : EpisodeRepository {
    override fun observeEpisodes(): Flow<List<Episode>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEpisode(number: Int): Flow<Episode?> = dao.observe(number).map { it?.toDomain() }

    override suspend fun sync(): SyncResult {
        val index = try {
            remote.index()
        } catch (e: IOException) {
            return SyncResult.Failure(e.message ?: "Could not fetch index")
        }
        val stored = dao.shas().associate { it.number to it.sha }
        val newEpisodes = mutableListOf<Int>()
        val updated = mutableListOf<Int>()
        val failed = mutableListOf<Int>()
        index.episodes
            .distinctBy { it.episode }
            .filter { stored[it.episode] != it.sha }
            .sortedBy { it.episode }
            .forEach { entry ->
                val rows = try {
                    remote.episode(entry.episode).toRows(entry.sha)
                } catch (ignored: IOException) {
                    null
                } catch (ignored: DateTimeParseException) {
                    null
                }
                if (rows != null && rows.episode.number == entry.episode && store(rows)) {
                    if (entry.episode in stored) updated += entry.episode else newEpisodes += entry.episode
                } else {
                    failed += entry.episode
                }
            }
        return SyncResult.Success(newEpisodes, updated, failed)
    }

    /** False when the database refuses the write; the episode is retried on the next sync. */
    private suspend fun store(rows: EpisodeRows): Boolean = try {
        dao.upsert(rows.episode, rows.tickers, rows.sectors)
        true
    } catch (ignored: SQLException) {
        false
    }
}
