package app.hedgefundtips.ui.stock

import androidx.lifecycle.SavedStateHandle
import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment as DomainSentiment
import app.hedgefundtips.domain.insights.InsightsUseCase
import app.hedgefundtips.domain.market.ChartRange as MarketRange
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.fakes.TestEpisodes
import app.hedgefundtips.fakes.TestMarket
import app.hedgefundtips.fakes.TestPositions
import app.hedgefundtips.ui.components.ChartRange
import app.hedgefundtips.ui.components.Sentiment
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StockViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-11T08:00:00Z"), ZoneOffset.UTC)

    // Made-up position and episodes.
    private val positions = TestPositions(listOf(position(7, "AAA", qty = "3")))
    private val episodes = TestEpisodes(
        listOf(episode(101, "AAA" to DomainSentiment.POSITIVE), episode(102, "AAA" to DomainSentiment.NEGATIVE)),
    )
    private val news = NewsItem("Demo news", "Demo Wire", Instant.EPOCH, "https://example.com/n")
    private val market = TestMarket(
        stats = mapOf(
            "AAA" to KeyStats(
                "AAA",
                peRatio = BigDecimal("20"),
                sector = "Technology",
                industry = "Semiconductors",
                nextEarnings = Instant.parse("2026-12-01T00:00:00Z"),
            ),
        ),
        newsBySymbol = mapOf("AAA" to listOf(news)),
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(ticker: String = "AAA") = StockViewModel(
        SavedStateHandle(mapOf(STOCK_TICKER_ARG to ticker)),
        positions,
        market,
        InsightsUseCase(episodes, market),
        clock,
    )

    @Test
    fun showsPricePositionStatsTomAndNews() = runTest {
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(BigDecimal("10"), state.price)
        assertEquals(0, BigDecimal("1").compareTo(state.dayChange))
        assertEquals(0, BigDecimal("11.11").compareTo(state.dayChangePercent))
        assertEquals(0, BigDecimal("30").compareTo(state.position?.valueEur))
        assertEquals(BigDecimal("20"), state.stats?.peRatio)
        assertNull(state.stats?.nextEarnings) // already past: hidden
        assertEquals(listOf(102, 101), state.tomSaid.map { it.episodeNumber })
        assertEquals(Sentiment.Positive, state.tomSaid[0].wasSentiment)
        assertNull(state.tomSaid[1].wasSentiment)
        assertEquals(listOf("semiconductors"), state.sectorNotes.map { it.sector }.distinct())
        assertEquals(listOf(news), state.news)
        assertEquals(listOf(listOf("AAA") to false), market.quoteCalls)
    }

    @Test
    fun changingTheRangeLoadsThatChart() = runTest {
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.selectRange(ChartRange.Year)
        assertEquals(listOf(MarketRange.MONTH, MarketRange.YEAR), market.chartCalls.map { it.second })
        assertEquals(ChartRange.Year, vm.state.value.range)
        assertEquals(2, vm.state.value.chart.size)
    }

    @Test
    fun offlineShowsTheCacheAsStale() = runTest {
        market.error = "offline"
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertTrue(vm.state.value.stale)
        assertEquals(Instant.EPOCH, vm.state.value.pricesAt)
        assertEquals(BigDecimal("10"), vm.state.value.price)
    }

    @Test
    fun deleteRemovesThePositionAndLeaves() = runTest {
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        var left = false
        val quotesBefore = market.quoteCalls.size
        vm.delete { left = true }
        assertEquals(listOf(7L), positions.deleted)
        assertTrue(left)
        assertEquals("no reload while leaving", quotesBefore, market.quoteCalls.size)
        assertNull(vm.state.value.position)
    }

    @Test
    fun aTickerThatIsNotHeldStillShowsWhatTomSaid() = runTest {
        positions.flow.value = emptyList()
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertNull(vm.state.value.position)
        assertTrue(vm.state.value.tomLoaded)
        assertEquals(listOf(102, 101), vm.state.value.tomSaid.map { it.episodeNumber })
    }

    @Test
    fun aTickerThatIsNotHeldHasNoPositionAndCannotBeDeleted() = runTest {
        val vm = vm("ZZZ")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertNull(vm.state.value.position)
        vm.delete { error("must not leave") }
        assertTrue(positions.deleted.isEmpty())
    }
}
