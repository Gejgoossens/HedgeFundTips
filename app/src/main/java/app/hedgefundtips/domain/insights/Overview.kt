package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.TickerMention
import app.hedgefundtips.domain.market.SymbolMatcher
import app.hedgefundtips.domain.portfolio.Position
import java.time.LocalDate

/** A holding with Tom's latest mention of it (null when he never named it in the episodes on the phone). */
data class HoldingView(val position: Position, val latest: MentionInEpisode?)

/** A ticker the owner doesn't hold that Tom was positive on in his latest recent mention. */
data class Idea(
    val mention: TickerMention,
    val episodeNumber: Int,
    val date: LocalDate,
    /** How many of the recent episodes named it. */
    val times: Int,
)

/** The management overview: Tom's view per holding and his new ideas (docs/spec.md, Tom's overview). */
object Overview {
    /** How far back new ideas look. */
    const val RECENT_EPISODES = 10

    /** Every holding with Tom's latest mention; one per ticker root, like everywhere episodes meet positions. */
    fun holdings(positions: List<Position>, history: List<Episode>): List<HoldingView> =
        positions.distinctBy { SymbolMatcher.key(it.ticker) }
            .map { HoldingView(it, Insights.mentionsOf(it.ticker, history).firstOrNull()) }

    /**
     * Tickers from the [RECENT_EPISODES] newest episodes that no position matches and whose latest mention there
     * is positive. Newest first.
     */
    fun ideas(positions: List<Position>, history: List<Episode>): List<Idea> {
        val held = positions.map { SymbolMatcher.key(it.ticker) }.toSet()
        val recent = history.sortedByDescending { it.number }.take(RECENT_EPISODES)
        val byTicker = recent.flatMap { episode ->
            episode.tickers.distinctBy { SymbolMatcher.key(it.ticker) }.map { episode to it }
        }.filter { (_, mention) -> SymbolMatcher.key(mention.ticker) !in held }
            .groupBy { (_, mention) -> SymbolMatcher.key(mention.ticker) }
        return byTicker.values.mapNotNull { mentions ->
            val (episode, latest) = mentions.first() // recent is newest first
            if (latest.sentiment != Sentiment.POSITIVE) return@mapNotNull null
            Idea(latest, episode.number, episode.date, mentions.size)
        }.sortedWith(compareByDescending<Idea> { it.episodeNumber }.thenByDescending { it.times })
    }
}
