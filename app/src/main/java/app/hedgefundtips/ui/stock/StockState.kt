package app.hedgefundtips.ui.stock

import app.hedgefundtips.domain.insights.StockInsights
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.PortfolioMaths
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionResult
import app.hedgefundtips.domain.portfolio.Quote
import app.hedgefundtips.ui.components.ChartRange
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.episodes.toUi
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** The owner's position, valued in EUR. Value fields are null when there is no price. */
data class PositionPart(
    val quantity: BigDecimal,
    val averagePrice: BigDecimal,
    val currency: String,
    val valueEur: BigDecimal?,
    val returnEur: BigDecimal?,
    val returnPercent: BigDecimal?,
)

/** One episode's words on this ticker. [wasSentiment] is set when Tom's view changed since his last mention. */
data class TomSaid(
    val episodeNumber: Int,
    /** The ticker as the episode spells it (may differ from the position's, e.g. ASML vs ASML.AS). */
    val ticker: String,
    val date: LocalDate,
    val sentiment: Sentiment,
    val note: String,
    val wasSentiment: Sentiment?,
)

data class SectorNote(val episodeNumber: Int, val sector: String, val sentiment: Sentiment, val note: String)

data class StockUiState(
    val ticker: String,
    val loading: Boolean = true,
    val name: String? = null,
    val position: PositionPart? = null,
    val price: BigDecimal? = null,
    val currency: String? = null,
    val dayChange: BigDecimal? = null,
    val dayChangePercent: BigDecimal? = null,
    /** "As of" for the price; [stale] when the last refresh failed and the cache is shown. */
    val pricesAt: Instant? = null,
    val stale: Boolean = false,
    val range: ChartRange = ChartRange.Month,
    val chart: List<Float> = emptyList(),
    val stats: KeyStats? = null,
    /** [KeyStats.nextEarnings] as a date in the phone's zone; null when unknown or already past. */
    val earningsDate: LocalDate? = null,
    /** False until Tom's notes are loaded, so "not mentioned yet" never shows before they arrive. */
    val tomLoaded: Boolean = false,
    val tomSaid: List<TomSaid> = emptyList(),
    val sectorNotes: List<SectorNote> = emptyList(),
    val news: List<NewsItem> = emptyList(),
)

/** Everything fetched for one stock; each part may be missing while loading or offline. */
data class StockData(
    val quote: Cached<Map<String, MarketQuote>>? = null,
    val fx: FxRates? = null,
    val chart: ChartSeries? = null,
    val stats: KeyStats? = null,
    val insights: StockInsights? = null,
    val news: List<NewsItem> = emptyList(),
)

private val HUNDRED = BigDecimal(100)

private fun tomSaid(insights: StockInsights): List<TomSaid> = insights.mentions.map { m ->
    TomSaid(
        m.episodeNumber,
        m.mention.ticker,
        m.date,
        m.mention.sentiment.toUi(),
        m.mention.noteNl,
        m.change.previous?.sentiment?.toUi()?.takeIf { m.change.changed },
    )
}

/** Pure mapping. A next-earnings date before [today] is dropped (Yahoo can list a date just reported). */
fun stockState(ticker: String, position: Position?, data: StockData, range: ChartRange, clock: Clock): StockUiState {
    val today = LocalDate.now(clock)
    val quote = data.quote?.value?.get(ticker)
    val valuation = if (position != null && data.fx != null) {
        val result = PortfolioMaths.valuate(
            position,
            quote?.let { Quote(it.price, it.previousClose, it.currency) },
            data.fx,
        )
        (result as? PositionResult.Valued)?.valuation
    } else {
        null
    }
    val dayChange = quote?.previousClose?.let { quote.price.subtract(it) }
    val stats = data.stats?.let { s ->
        s.copy(nextEarnings = s.nextEarnings?.takeIf { !it.atZone(clock.zone).toLocalDate().isBefore(today) })
    }
    return StockUiState(
        ticker = ticker,
        loading = false,
        name = position?.name,
        position = position?.let {
            PositionPart(
                it.quantity,
                it.averageBuyPrice,
                it.currency,
                valuation?.value,
                valuation?.returnAbsolute,
                valuation?.returnPercent,
            )
        },
        price = quote?.price,
        currency = quote?.currency,
        dayChange = dayChange,
        dayChangePercent = quote?.previousClose?.takeIf { it.signum() != 0 }?.let {
            dayChange?.multiply(HUNDRED)?.divide(it, MathContext.DECIMAL128)?.setScale(2, RoundingMode.HALF_UP)
        },
        pricesAt = data.quote?.fetchedAt,
        stale = data.quote?.error != null,
        range = range,
        chart = data.chart?.points.orEmpty().map { it.close.toFloat() },
        stats = stats,
        earningsDate = stats?.nextEarnings?.atZone(clock.zone)?.toLocalDate(),
        tomLoaded = data.insights != null,
        tomSaid = data.insights?.let(::tomSaid).orEmpty(),
        sectorNotes = data.insights?.sectorSignals.orEmpty().map {
            SectorNote(
                it.episode.number,
                it.touch.signal.sector,
                it.touch.signal.sentiment.toUi(),
                it.touch.signal.noteNl,
            )
        },
        news = data.news.distinctBy { it.link },
    )
}
