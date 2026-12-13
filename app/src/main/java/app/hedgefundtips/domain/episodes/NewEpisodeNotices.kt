package app.hedgefundtips.domain.episodes

import app.hedgefundtips.domain.portfolio.Position

/** One "new episode" notification: the episode and the held tickers Tom mentioned (empty when none). */
data class EpisodeNotice(val number: Int, val title: String, val heldTickers: List<String>)

/** What to show, and the new "last notified" episode number to store (null while nothing is stored yet). */
data class NoticeDecision(val notices: List<EpisodeNotice>, val lastNotified: Int?)

/**
 * Decides which stored episodes get a notification. The store keeps the highest episode number already
 * handled ([lastNotified]), so each episode notifies at most once, also across restarts and re-syncs.
 * - First run (nothing handled yet): no notifications; everything already stored counts as handled (backfill).
 * - Later: every stored episode newer than [lastNotified], newest [MAX_NOTICES] only, oldest first.
 * Older episodes that arrive later (a pipeline backfill) are below the mark and never notify.
 */
object NewEpisodeNotices {
    const val MAX_NOTICES = 3

    fun decide(stored: List<Episode>, lastNotified: Int?, positions: List<Position>): NoticeDecision {
        val newest = stored.maxOfOrNull { it.number }
        if (lastNotified == null) return NoticeDecision(emptyList(), newest)
        val fresh = stored.filter { it.number > lastNotified }.sortedBy { it.number }.takeLast(MAX_NOTICES)
        val notices = fresh.map { episode ->
            val held = HoldingMentions.mentioned(episode, positions).map { it.position.ticker }.distinct()
            EpisodeNotice(episode.number, episode.titleNl, held)
        }
        return NoticeDecision(notices, maxOf(lastNotified, newest ?: lastNotified))
    }
}
