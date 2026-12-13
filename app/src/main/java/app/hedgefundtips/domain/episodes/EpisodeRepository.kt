package app.hedgefundtips.domain.episodes

import kotlinx.coroutines.flow.Flow

interface EpisodeRepository {
    /** All stored episodes, newest first. */
    fun observeEpisodes(): Flow<List<Episode>>

    fun observeEpisode(number: Int): Flow<Episode?>

    /** Downloads episodes that are new or changed. Stored data stays intact when this fails. */
    suspend fun sync(): SyncResult
}

sealed interface SyncResult {
    /**
     * [newEpisodes]: numbers stored for the first time. [updatedEpisodes]: numbers whose content changed.
     * [failedEpisodes]: numbers whose file could not be fetched or read; they are retried on the next sync.
     */
    data class Success(
        val newEpisodes: List<Int>,
        val updatedEpisodes: List<Int>,
        val failedEpisodes: List<Int> = emptyList(),
    ) : SyncResult

    /** The index could not be fetched or read; nothing was changed. */
    data class Failure(val reason: String) : SyncResult
}
