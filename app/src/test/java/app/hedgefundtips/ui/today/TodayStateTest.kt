package app.hedgefundtips.ui.today

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.PortfolioMaths
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.domain.portfolio.Quote
import app.hedgefundtips.ui.components.ChartRange
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TodayStateTest {
    private val now = LocalDateTime.of(2026, 12, 11, 9, 30)
    private val positions = listOf(
        position(1, "AAA"),
        position(2, "BBB"),
        position(3, "ETF1", type = PositionType.ETF),
    )

    @Test
    fun greetingFollowsTheClock() {
        assertEquals(Greeting.Morning, greetingAt(LocalTime.of(11, 59)))
        assertEquals(Greeting.Afternoon, greetingAt(LocalTime.NOON))
        assertEquals(Greeting.Evening, greetingAt(LocalTime.of(18, 0)))
    }

    @Test
    fun countsTilesAndMarksHoldingsTomMentioned() {
        val latest = episode(102, "BBB" to Sentiment.NEGATIVE, "ZZZ" to Sentiment.POSITIVE)
        val state = todayState(now, positions, latest, MarketSnapshot(), ChartRange.Month)

        assertEquals(1, state.mentionedCount)
        assertEquals(2, state.stockCount)
        assertEquals(1, state.etfCount)
        assertEquals(listOf("BBB"), state.latestEpisode?.mentionedTickers)
        assertEquals("BBB", state.holdings.first().ticker)
        assertEquals(listOf(true, false, false), state.holdings.map { it.mentionedByTom })
    }

    @Test
    fun valuesComeFromPortfolioMaths() {
        val quotes = mapOf("AAA" to Quote(BigDecimal("5"), BigDecimal("4"), "EUR"))
        val portfolio = PortfolioMaths.portfolio(positions, quotes, FxRates(emptyMap()))
        val state = todayState(now, positions, null, MarketSnapshot(portfolio), ChartRange.Month)

        val aaa = state.holdings.first { it.ticker == "AAA" }
        assertEquals("50.00", aaa.value?.toPlainString())
        assertEquals("10.00", aaa.dayChange?.toPlainString())
        assertNull(state.holdings.first { it.ticker == "BBB" }.value)
        assertEquals(2, state.totals?.noPriceCount)
        assertEquals("AAA", state.holdings.first().ticker) // valued holdings first
    }

    @Test
    fun emptyStates() {
        val state = todayState(now, emptyList(), null, MarketSnapshot(), ChartRange.Month)
        assertFalse(state.hasPositions)
        assertNull(state.totals)
        assertNull(state.latestEpisode)
    }

    @Test
    fun staleFlagFollowsMarketError() {
        val state = todayState(now, positions, null, MarketSnapshot(error = "offline"), ChartRange.Week)
        assertEquals(true, state.pricesStale)
        assertEquals(ChartRange.Week, state.range)
    }
}
