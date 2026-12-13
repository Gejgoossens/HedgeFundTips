package app.hedgefundtips.data.system

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.NewEpisodeNotices
import app.hedgefundtips.domain.episodes.NotificationState
import app.hedgefundtips.domain.episodes.SyncResult
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * The work of the one background job (ADR 0007): sync episodes, then notify about new ones.
 * Later work (price refresh, alerts) plugs in here. Returns false when the job should retry later.
 */
class EpisodeSyncRunner @Inject constructor(
    private val episodes: EpisodeRepository,
    private val positions: PositionRepository,
    private val state: NotificationState,
    private val notifier: EpisodeNotifier,
) {
    suspend fun run(): Boolean {
        val result = episodes.sync()
        // Notify from what is stored, not from this sync's result: opening the app also syncs (without notifying).
        val stored = episodes.observeEpisodes().first()
        val decision = NewEpisodeNotices.decide(
            stored,
            state.lastNotifiedEpisode(),
            positions.observePositions().first(),
        )
        // Store the mark before showing anything: an episode notifies at most once, even if showing fails.
        decision.lastNotified?.let { state.setLastNotifiedEpisode(it) }
        decision.notices.forEach(notifier::showNewEpisode)
        return result is SyncResult.Success
    }
}
