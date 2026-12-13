package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.TickerMention
import app.hedgefundtips.domain.market.Sectors
import app.hedgefundtips.domain.market.SymbolMatcher
import java.time.LocalDate

/** The last earlier episode that mentioned a ticker. */
data class PreviousMention(val episodeNumber: Int, val date: LocalDate, val sentiment: Sentiment)

/** How Tom's view on [ticker] in one episode compares with the last earlier episode that mentioned it. */
data class ViewChange(val ticker: String, val sentiment: Sentiment, val previous: PreviousMention?) {
    /** First-ever mention: "new", never a change. */
    val isFirstMention: Boolean get() = previous == null

    /** A real change needs two known sentiments that differ; an unknown value is never called a change. */
    val changed: Boolean
        get() = previous != null &&
            sentiment != Sentiment.UNKNOWN &&
            previous.sentiment != Sentiment.UNKNOWN &&
            previous.sentiment != sentiment
}

/** A holding with its market data sector and industry (both null when unknown, e.g. an ETF). */
data class HoldingSector(val ticker: String, val sector: String?, val industry: String?)

/** A sector signal and the holdings it touches. */
data class SectorTouch(val signal: SectorSignal, val tickers: List<String>)

/** One episode's mention of a ticker, for "what Tom said over time". */
data class MentionInEpisode(
    val episodeNumber: Int,
    val date: LocalDate,
    val mention: TickerMention,
    val change: ViewChange,
)

/** Pure insight rules (docs/spec.md, Insights). Episodes may come in any order; gaps in numbers are fine. */
object Insights {
    /**
     * One entry per distinct ticker in [episode], in episode order. When an episode names a ticker more than
     * once, its first mention counts, here and in [history].
     */
    fun viewChanges(episode: Episode, history: List<Episode>): List<ViewChange> {
        val earlier = history.filter { it.number < episode.number }.sortedByDescending { it.number }
        return firstMentions(episode).map { mention ->
            val key = SymbolMatcher.key(mention.ticker)
            val previous = earlier.firstNotNullOfOrNull { old ->
                firstMentions(old).firstOrNull { SymbolMatcher.key(it.ticker) == key }
                    ?.let { PreviousMention(old.number, old.date, it.sentiment) }
            }
            ViewChange(mention.ticker, mention.sentiment, previous)
        }
    }

    /** The sector entries of [episode] that touch at least one holding, with the holdings they touch. */
    fun sectorSignals(episode: Episode, holdings: List<HoldingSector>): List<SectorTouch> =
        episode.sectors.mapNotNull { signal ->
            val touched = holdings.filter { Sectors.touches(signal.sector, it.sector, it.industry) }
                .map { it.ticker }
                .distinct()
            touched.takeIf { it.isNotEmpty() }?.let { SectorTouch(signal, it) }
        }

    /** Every episode that mentioned [ticker], newest first, each with its view change. One pass over the history. */
    fun mentionsOf(ticker: String, history: List<Episode>): List<MentionInEpisode> {
        val key = SymbolMatcher.key(ticker)
        var previous: PreviousMention? = null
        val oldestFirst = history.sortedBy { it.number }.mapNotNull { episode ->
            firstMentions(episode).firstOrNull { SymbolMatcher.key(it.ticker) == key }?.let { mention ->
                val change = ViewChange(mention.ticker, mention.sentiment, previous)
                previous = PreviousMention(episode.number, episode.date, mention.sentiment)
                MentionInEpisode(episode.number, episode.date, mention, change)
            }
        }
        return oldestFirst.reversed()
    }

    private fun firstMentions(episode: Episode): List<TickerMention> =
        episode.tickers.distinctBy { SymbolMatcher.key(it.ticker) }
}
