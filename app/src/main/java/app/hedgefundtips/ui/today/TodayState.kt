package app.hedgefundtips.ui.today

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.HoldingMentions
import app.hedgefundtips.domain.portfolio.Portfolio
import app.hedgefundtips.domain.portfolio.PortfolioTotals
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionResult
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.ui.components.ChartRange
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Greeting { Morning, Afternoon, Evening }

data class LatestEpisodeCard(
    val number: Int,
    val date: LocalDate,
    val title: String,
    val mentionedTickers: List<String>,
)

/** One holding on Today. Amounts in EUR; null when there is no price. */
data class HoldingRow(
    val id: Long,
    val ticker: String,
    val name: String,
    val value: BigDecimal?,
    val dayChange: BigDecimal?,
    val returnPercent: BigDecimal?,
    val mentionedByTom: Boolean,
)

data class TodayUiState(
    val greeting: Greeting = Greeting.Morning,
    val date: LocalDate = LocalDate.MIN,
    val hasPositions: Boolean = false,
    val totals: PortfolioTotals? = null,
    val pricesAt: Instant? = null,
    val pricesStale: Boolean = false,
    val mentionedCount: Int = 0,
    val stockCount: Int = 0,
    val etfCount: Int = 0,
    val range: ChartRange = ChartRange.Month,
    val chart: List<Float> = emptyList(),
    val latestEpisode: LatestEpisodeCard? = null,
    val holdings: List<HoldingRow> = emptyList(),
)

/** What the market side knows right now; empty until the first refresh finishes. */
data class MarketSnapshot(
    val portfolio: Portfolio? = null,
    val pricesAt: Instant? = null,
    val error: String? = null,
    val chart: List<BigDecimal> = emptyList(),
)

private val AFTERNOON = LocalTime.NOON
private val EVENING = LocalTime.of(18, 0)

fun greetingAt(time: LocalTime): Greeting = when {
    time.isBefore(AFTERNOON) -> Greeting.Morning
    time.isBefore(EVENING) -> Greeting.Afternoon
    else -> Greeting.Evening
}

/** Pure mapping from repositories' data to what Today shows. */
fun todayState(
    now: LocalDateTime,
    positions: List<Position>,
    latest: Episode?,
    market: MarketSnapshot,
    range: ChartRange,
): TodayUiState {
    val mentioned = latest?.let { HoldingMentions.mentioned(it, positions) }.orEmpty()
    val mentionedIds = mentioned.map { it.position.id }.toSet()
    val results = market.portfolio?.results.orEmpty().associateBy { it.position.id }
    val holdings = positions.map { position ->
        val valuation = (results[position.id] as? PositionResult.Valued)?.valuation
        HoldingRow(
            id = position.id,
            ticker = position.ticker,
            name = position.name,
            value = valuation?.value,
            dayChange = valuation?.dayChange,
            returnPercent = valuation?.returnPercent,
            mentionedByTom = position.id in mentionedIds,
        )
    }.sortedWith(compareByDescending<HoldingRow> { it.mentionedByTom }.thenByDescending { it.value ?: BigDecimal.ZERO })
    return TodayUiState(
        greeting = greetingAt(now.toLocalTime()),
        date = now.toLocalDate(),
        hasPositions = positions.isNotEmpty(),
        totals = market.portfolio?.totals?.takeIf { positions.isNotEmpty() },
        pricesAt = market.pricesAt,
        pricesStale = market.error != null,
        mentionedCount = mentioned.size,
        stockCount = positions.count { it.type == PositionType.STOCK },
        etfCount = positions.count { it.type == PositionType.ETF },
        range = range,
        chart = market.chart.map { it.toFloat() },
        latestEpisode = latest?.let { episode ->
            LatestEpisodeCard(episode.number, episode.date, episode.titleNl, mentioned.map { it.position.ticker })
        },
        holdings = holdings,
    )
}
