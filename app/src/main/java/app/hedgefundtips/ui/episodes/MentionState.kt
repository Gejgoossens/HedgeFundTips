package app.hedgefundtips.ui.episodes

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.insights.Insights
import app.hedgefundtips.domain.market.SymbolMatcher
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.components.Sentiment
import java.time.LocalDate

/**
 * What Tom said about one ticker in one episode (#38). [detail], [quote] and [timestamp] are null for episodes
 * summarised before the pipeline added them. [wasSentiment] is set when his view changed since the mention before.
 */
data class MentionDetail(
    val episodeNumber: Int,
    val date: LocalDate,
    val episodeTitle: String,
    /** Only http(s) links; empty otherwise, so the link is hidden. */
    val url: String,
    val ticker: String,
    /** The holding's name when the owner holds it. */
    val name: String?,
    val sentiment: Sentiment,
    val wasSentiment: Sentiment?,
    val note: String,
    val detail: String?,
    val quote: String?,
    val timestamp: String?,
) {
    val hasMore: Boolean get() = detail != null || quote != null || timestamp != null
}

sealed interface MentionState {
    data object Loading : MentionState

    data object NotFound : MentionState

    data class Loaded(val detail: MentionDetail) : MentionState
}

/** Null when the episode isn't on the phone or doesn't mention [ticker]. Matching is by [SymbolMatcher]. */
fun mentionDetail(number: Int, ticker: String, episodes: List<Episode>, positions: List<Position>): MentionDetail? {
    val episode = episodes.firstOrNull { it.number == number }
    val said = Insights.mentionsOf(ticker, episodes).firstOrNull { it.episodeNumber == number }
    if (episode == null || said == null) return null
    val key = SymbolMatcher.key(ticker)
    return MentionDetail(
        episodeNumber = episode.number,
        date = episode.date,
        episodeTitle = episode.titleNl,
        url = episode.url.takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty(),
        ticker = said.mention.ticker,
        name = positions.firstOrNull { SymbolMatcher.key(it.ticker) == key }?.name,
        sentiment = said.mention.sentiment.toUi(),
        wasSentiment = said.change.previous?.sentiment?.toUi()?.takeIf { said.change.changed },
        note = said.mention.noteNl,
        detail = said.mention.detailNl,
        quote = said.mention.quote,
        timestamp = said.mention.timestamp,
    )
}
