package app.hedgefundtips.data.system

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.NewEpisodeNotices
import app.hedgefundtips.domain.episodes.NotificationState
import app.hedgefundtips.domain.episodes.SyncResult
import app.hedgefundtips.domain.insights.HeadwindNotice
import app.hedgefundtips.domain.insights.InsightsUseCase
import app.hedgefundtips.domain.settings.AlertSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * The work of the one background job (ADR 0007): sync episodes, then notify about new ones, plus a
 * headwind alert (#15) for a new episode that is negative on a holding or its sector, when that switch is on.
 * Returns false when the job should retry later.
 */
class EpisodeSyncRunner @Inject constructor(
    private val episodes: EpisodeRepository,
    private val positions: PositionRepository,
    private val state: NotificationState,
    private val notifier: EpisodeNotifier,
    private val insights: InsightsUseCase,
    private val settings: AlertSettings,
) {
    suspend fun run(): Boolean {
        val result = episodes.sync()
        // Notify from what is stored, not from this sync's result: opening the app also syncs (without notifying).
        val stored = episodes.observeEpisodes().first()
        val held = positions.observePositions().first()
        val decision = NewEpisodeNotices.decide(stored, state.lastNotifiedEpisode(), held)
        // Store the mark before showing anything: an episode notifies at most once, even if showing fails.
        decision.lastNotified?.let { state.setLastNotifiedEpisode(it) }
        val headwindsOn = settings.observeHeadwindAlerts().first()
        // All normal notices first: the headwind lookup can touch the network, so it must never hold them back.
        decision.notices.forEach(notifier::showNewEpisode)
        if (!headwindsOn) return result is SyncResult.Success
        for (notice in decision.notices) {
            val episode = stored.firstOrNull { it.number == notice.number }
            if (episode != null) {
                val headwinds = insights.headwinds(episode, held)
                if (headwinds.isNotEmpty()) {
                    notifier.showHeadwind(
                        HeadwindNotice(notice.number, notice.title, headwinds),
                    )
                }
            }
        }
        return result is SyncResult.Success
    }
}
