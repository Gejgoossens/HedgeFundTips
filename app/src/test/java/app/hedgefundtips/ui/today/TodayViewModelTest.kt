package app.hedgefundtips.ui.today

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.SyncResult
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartPoint
import app.hedgefundtips.domain.market.ChartRange as MarketRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.components.ChartRange
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class StubPositions(list: List<Position>) : PositionRepository {
    val flow = MutableStateFlow(list)

    override fun observePositions(): Flow<List<Position>> = flow

    override suspend fun add(position: Position): Long = error("unused")

    override suspend fun update(position: Position) = error("unused")

    override suspend fun delete(id: Long) = error("unused")

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    override suspend fun merge(positions: List<Position>) = error("unused")
}

private class StubEpisodes(private val list: List<Episode>) : EpisodeRepository {
    var syncs = 0

    override fun observeEpisodes(): Flow<List<Episode>> = flowOf(list)

    override fun observeEpisode(number: Int): Flow<Episode?> = flowOf(list.firstOrNull { it.number == number })

    override suspend fun sync(): SyncResult {
        syncs++
        return SyncResult.Failure("offline")
    }
}

private class StubMarket(private val error: String? = null) : MarketRepository {
    val chartRanges = mutableListOf<MarketRange>()

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean) = Cached(
        symbols.associateWith { MarketQuote(it, BigDecimal("10"), BigDecimal("9"), "EUR", Instant.EPOCH) },
        Instant.EPOCH,
        error,
    )

    override suspend fun chart(symbol: String, range: MarketRange): Cached<ChartSeries?> {
        chartRanges += range
        val points =
            listOf(
                ChartPoint(Instant.ofEpochSecond(1), BigDecimal("10")),
                ChartPoint(Instant.ofEpochSecond(2), BigDecimal("12")),
            )
        return Cached(ChartSeries(symbol, range, "EUR", points), Instant.EPOCH)
    }

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean) =
        Cached(FxRates(emptyMap()), Instant.EPOCH)

    override suspend fun search(query: String): Result<List<Instrument>> = error("unused")

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> = error("unused")

    override suspend fun news(symbol: String): Cached<List<NewsItem>> = error("unused")
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-11T08:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun syncsOnOpenAndShowsValuesChartAndLatestEpisode() = runTest {
        val episodes = StubEpisodes(listOf(episode(102, "AAA" to Sentiment.POSITIVE)))
        val market = StubMarket()
        val vm = TodayViewModel(StubPositions(listOf(position(1, "AAA", qty = "2"))), episodes, market, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        val state = vm.state.value
        assertEquals(1, episodes.syncs)
        assertEquals("20.00", state.totals?.value?.toPlainString())
        assertEquals(listOf(20f, 24f), state.chart)
        assertEquals(102, state.latestEpisode?.number)
        assertEquals(1, state.mentionedCount)
        assertEquals(Greeting.Morning, state.greeting)
    }

    @Test
    fun changingTheRangeReloadsTheChartForThatRange() = runTest {
        val market = StubMarket()
        val vm = TodayViewModel(StubPositions(listOf(position(1, "AAA"))), StubEpisodes(emptyList()), market, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.selectRange(ChartRange.Week)
        assertEquals(listOf(MarketRange.MONTH, MarketRange.WEEK), market.chartRanges)
        assertEquals(ChartRange.Week, vm.state.value.range)
    }

    @Test
    fun failedRefreshIsShownAsStale() = runTest {
        val vm =
            TodayViewModel(
                StubPositions(listOf(position(1, "AAA"))),
                StubEpisodes(emptyList()),
                StubMarket("offline"),
                clock,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertTrue(vm.state.value.pricesStale)
    }

    @Test
    fun noPositionsMeansNoMarketCalls() = runTest {
        val market = StubMarket()
        val vm = TodayViewModel(StubPositions(emptyList()), StubEpisodes(emptyList()), market, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertTrue(market.chartRanges.isEmpty())
        assertEquals(false, vm.state.value.hasPositions)
    }
}
