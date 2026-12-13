package app.hedgefundtips.domain.episodes

import app.hedgefundtips.domain.market.SymbolMatcher
import app.hedgefundtips.domain.portfolio.Position

/** A ticker Tom mentioned that the owner holds. */
data class HoldingMention(val position: Position, val mention: TickerMention)

/**
 * Splits an episode's tickers into the owner's holdings and new ideas (not held).
 * Matching is by [SymbolMatcher]: case, share-class spelling and exchange suffix don't matter.
 */
object HoldingMentions {
    fun key(symbol: String): String = SymbolMatcher.key(symbol)

    fun mentioned(episode: Episode, positions: List<Position>): List<HoldingMention> {
        val byKey = positions.associateBy { key(it.ticker) }
        return episode.tickers.mapNotNull { mention -> byKey[key(mention.ticker)]?.let { HoldingMention(it, mention) } }
    }

    fun newIdeas(episode: Episode, positions: List<Position>): List<TickerMention> {
        val held = positions.map { key(it.ticker) }.toSet()
        return episode.tickers.filter { key(it.ticker) !in held }
    }

    fun mentionsAnyHolding(episode: Episode, positions: List<Position>): Boolean =
        mentioned(episode, positions).isNotEmpty()
}
