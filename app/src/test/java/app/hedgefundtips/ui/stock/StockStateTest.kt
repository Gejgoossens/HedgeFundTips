package app.hedgefundtips.ui.stock

import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.ui.components.ChartRange
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StockStateTest {
    // 11 Dec 2026, 08:00 in Amsterdam.
    private val clock = Clock.fixed(Instant.parse("2026-12-11T07:00:00Z"), ZoneId.of("Europe/Amsterdam"))

    private fun earningsShown(at: String): Instant? {
        val stats = KeyStats("AAA", nextEarnings = Instant.parse(at))
        return stockState("AAA", null, StockData(stats = stats), ChartRange.Month, clock).stats?.nextEarnings
    }

    @Test
    fun pastEarningsDateIsHidden() = assertNull(earningsShown("2026-12-10T21:00:00Z"))

    @Test
    fun sameDayEarningsDateIsKept() {
        assertEquals(Instant.parse("2026-12-11T21:00:00Z"), earningsShown("2026-12-11T21:00:00Z"))
        // Late on the 10th in UTC is already the 11th in Amsterdam.
        assertEquals(Instant.parse("2026-12-10T23:30:00Z"), earningsShown("2026-12-10T23:30:00Z"))
    }

    @Test
    fun futureEarningsDateIsKept() =
        assertEquals(Instant.parse("2027-02-03T21:00:00Z"), earningsShown("2027-02-03T21:00:00Z"))

    @Test
    fun noQuoteMeansNoPriceAndNotStale() {
        val state = stockState("AAA", null, StockData(), ChartRange.Month, clock)
        assertNull(state.price)
        assertEquals(false, state.stale)
        assertEquals(false, state.loading)
    }

    @Test
    fun repeatedNewsLinksAreShownOnce() {
        val story = NewsItem("Demo", "Wire", Instant.EPOCH, "https://example.com/a")
        val data =
            StockData(
                news = listOf(story, story.copy(publisher = "Other wire"), story.copy(link = "https://example.com/b")),
            )
        val state = stockState("AAA", null, data, ChartRange.Month, clock)
        assertEquals(listOf("https://example.com/a", "https://example.com/b"), state.news.map { it.link })
    }

    @Test
    fun earningsDateIsInThePhonesZone() {
        val stats = KeyStats("AAA", nextEarnings = Instant.parse("2026-12-10T23:30:00Z"))
        val state = stockState("AAA", null, StockData(stats = stats), ChartRange.Month, clock)
        assertEquals(java.time.LocalDate.of(2026, 12, 11), state.earningsDate)
    }

    @Test
    fun keyStatsWithNothingToShowAreLeftOut() {
        assertEquals(false, KeyStats("AAA", currency = "EUR").hasAnyShown())
        assertEquals(true, KeyStats("AAA", peRatio = java.math.BigDecimal.TEN).hasAnyShown())
    }

    @Test
    fun onlyAPastEarningsDateLeavesNoKeyStatsBlock() {
        val stats = KeyStats("AAA", nextEarnings = Instant.parse("2026-12-01T21:00:00Z"))
        val state = stockState("AAA", null, StockData(stats = stats), ChartRange.Month, clock)
        // The screen checks the state's (already filtered) stats, so the block is left out.
        assertEquals(false, state.stats?.hasAnyShown())
    }
}
