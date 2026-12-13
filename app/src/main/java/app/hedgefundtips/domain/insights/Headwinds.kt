package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.HoldingMentions
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.portfolio.Position

/** Why a holding has a headwind: Tom was negative on the ticker itself, or on [sector] (null for a ticker). */
data class Headwind(val ticker: String, val sector: String? = null)

/** A headwind alert for one new episode. */
data class HeadwindNotice(val number: Int, val title: String, val headwinds: List<Headwind>)

/**
 * Holdings Tom was negative about in [episode]: a negative mention of the ticker, or a negative sector signal
 * touching the holding (docs/spec.md, Insights). A ticker named negatively is listed once, before sector reasons.
 */
object Headwinds {
    fun find(episode: Episode, positions: List<Position>, sectors: List<HoldingSector>): List<Headwind> {
        val byTicker = HoldingMentions.mentioned(episode, positions)
            .filter { it.mention.sentiment == Sentiment.NEGATIVE }
            .map { Headwind(it.position.ticker) }
            .distinct()
        val direct = byTicker.map { it.ticker }.toSet()
        val bySector = Insights.sectorSignals(episode, sectors)
            .filter { it.signal.sentiment == Sentiment.NEGATIVE }
            .flatMap { touch -> touch.tickers.filter { it !in direct }.map { Headwind(it, touch.signal.sector) } }
            .distinctBy { it.ticker }
        return byTicker + bySector
    }

    /** True when the episode could have a sector headwind, so sectors are worth looking up. */
    fun hasNegativeSector(episode: Episode): Boolean = episode.sectors.any { it.sentiment == Sentiment.NEGATIVE }
}
