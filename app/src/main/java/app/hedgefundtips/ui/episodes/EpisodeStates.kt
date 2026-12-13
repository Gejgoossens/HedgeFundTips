package app.hedgefundtips.ui.episodes

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.HoldingMentions
import app.hedgefundtips.domain.episodes.Sentiment as DomainSentiment
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.components.Sentiment
import java.time.LocalDate

data class EpisodeRow(
    val number: Int,
    val date: LocalDate,
    val title: String,
    val mentionsHolding: Boolean,
)

/** What Tom said about one ticker. [name] is the holding's name when the owner holds it. */
data class MentionRow(
    val ticker: String,
    val name: String?,
    val sentiment: Sentiment,
    val note: String,
)

data class EpisodeDetail(
    val number: Int,
    val date: LocalDate,
    val title: String,
    /** Only http(s) links; empty when the episode file has anything else, so the link is hidden. */
    val url: String,
    val summary: List<String>,
    val yourHoldings: List<MentionRow>,
    val newIdeas: List<MentionRow>,
)

sealed interface EpisodeDetailState {
    data object Loading : EpisodeDetailState

    data object NotFound : EpisodeDetailState

    data class Loaded(val detail: EpisodeDetail) : EpisodeDetailState
}

fun episodeRows(episodes: List<Episode>, positions: List<Position>): List<EpisodeRow> =
    episodes.sortedByDescending { it.number }.map {
        EpisodeRow(it.number, it.date, it.titleNl, HoldingMentions.mentionsAnyHolding(it, positions))
    }

fun episodeDetail(episode: Episode, positions: List<Position>): EpisodeDetail = EpisodeDetail(
    number = episode.number,
    date = episode.date,
    title = episode.titleNl,
    url = episode.url.takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty(),
    summary = episode.summaryNl,
    yourHoldings = HoldingMentions.mentioned(episode, positions).map {
        MentionRow(it.mention.ticker, it.position.name, it.mention.sentiment.toUi(), it.mention.noteNl)
    },
    newIdeas = HoldingMentions.newIdeas(episode, positions).map {
        MentionRow(it.ticker, null, it.sentiment.toUi(), it.noteNl)
    },
)

/** An unknown sentiment (a value this app version doesn't know) is shown as neutral. */
fun DomainSentiment.toUi(): Sentiment = when (this) {
    DomainSentiment.POSITIVE -> Sentiment.Positive
    DomainSentiment.NEGATIVE -> Sentiment.Negative
    DomainSentiment.NEUTRAL, DomainSentiment.UNKNOWN -> Sentiment.Neutral
}
