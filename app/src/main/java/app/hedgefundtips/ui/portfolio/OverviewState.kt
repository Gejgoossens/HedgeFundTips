package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.insights.Overview
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.episodes.toUi
import java.math.BigDecimal
import java.time.LocalDate

/** Portfolio shows either the positions list or Tom's overview. */
enum class PortfolioView { Positions, Overview }

/** One holding in Tom's overview. Tom's fields are null when he hasn't named it in the episodes on the phone. */
data class OverviewRow(
    val ticker: String,
    val name: String,
    val returnPercent: BigDecimal?,
    val sentiment: Sentiment?,
    val note: String?,
    val episodeNumber: Int?,
    val date: LocalDate?,
    /** Set when Tom's view changed since his mention before this one. */
    val wasSentiment: Sentiment?,
)

/** A new idea: a ticker the owner doesn't hold that Tom was positive on lately. */
data class IdeaRow(val ticker: String, val note: String, val episodeNumber: Int, val date: LocalDate, val times: Int)

/** Holdings grouped by Tom's latest view (negative first), and his new ideas. */
data class OverviewUiState(
    val negative: List<OverviewRow> = emptyList(),
    val positive: List<OverviewRow> = emptyList(),
    val neutral: List<OverviewRow> = emptyList(),
    val notMentioned: List<OverviewRow> = emptyList(),
    val ideas: List<IdeaRow> = emptyList(),
) {
    val hasHoldings: Boolean get() = negative.size + positive.size + neutral.size + notMentioned.size > 0
}

/** Pure mapping. [rows] gives each position's return (by id); a holding without a price shows no return. */
fun overviewState(positions: List<Position>, history: List<Episode>, rows: List<HoldingRow>): OverviewUiState {
    val returns = rows.associate { it.id to it.returnPercent }
    val all = Overview.holdings(positions, history).map { view ->
        val latest = view.latest
        OverviewRow(
            ticker = view.position.ticker,
            name = view.position.name,
            returnPercent = returns[view.position.id],
            sentiment = latest?.mention?.sentiment?.toUi(),
            note = latest?.mention?.noteNl,
            episodeNumber = latest?.episodeNumber,
            date = latest?.date,
            wasSentiment = latest?.change?.takeIf { it.changed }?.previous?.sentiment?.toUi(),
        )
    }
    // Within a group: Tom's most recent words first.
    val byRecency = compareByDescending<OverviewRow> { it.episodeNumber ?: -1 }.thenBy { it.ticker }
    return OverviewUiState(
        negative = all.filter { it.sentiment == Sentiment.Negative }.sortedWith(byRecency),
        positive = all.filter { it.sentiment == Sentiment.Positive }.sortedWith(byRecency),
        neutral = all.filter { it.sentiment == Sentiment.Neutral }.sortedWith(byRecency),
        notMentioned = all.filter { it.sentiment == null }.sortedBy { it.ticker },
        ideas = Overview.ideas(positions, history).map {
            IdeaRow(it.mention.ticker, it.mention.noteNl, it.episodeNumber, it.date, it.times)
        },
    )
}
