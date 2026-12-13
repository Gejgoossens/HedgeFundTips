package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.fakes.TestEpisodes
import app.hedgefundtips.fakes.TestMarket
import app.hedgefundtips.fakes.TestPositions
import java.math.BigDecimal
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PortfolioViewModelTest {
    // Made-up positions.
    private val positions = TestPositions(
        listOf(
            position(1, "AAA", qty = "2"),
            position(2, "BBB", qty = "5"),
            position(3, "ETF1", type = PositionType.ETF, qty = "1"),
        ),
    )
    private val market = TestMarket()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestMarket.vm(episodes: TestEpisodes = TestEpisodes()) = PortfolioViewModel(positions, episodes, this)

    @Test
    fun totalsAndHoldingsSplitIntoStocksAndEtfsLargestFirst() = runTest {
        val vm = market.vm(TestEpisodes(listOf(episode(5, "aaa" to Sentiment.NEGATIVE))))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val state = vm.state.value
        assertEquals(0, BigDecimal("80").compareTo(state.totals?.value))
        assertEquals(listOf("BBB", "AAA"), state.stocks.map { it.ticker })
        assertEquals(listOf("ETF1"), state.etfs.map { it.ticker })
        assertTrue(state.stocks.single { it.ticker == "AAA" }.mentionedByTom)
        assertEquals(listOf(listOf("AAA", "BBB", "ETF1") to false), market.quoteCalls)
    }

    @Test
    fun filterHidesTheOtherGroup() = runTest {
        val vm = market.vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.selectFilter(HoldingFilter.Etfs)
        assertFalse(vm.state.value.showStocks)
        assertTrue(vm.state.value.showEtfs)
        vm.selectFilter(HoldingFilter.Stocks)
        assertTrue(vm.state.value.showStocks)
        assertFalse(vm.state.value.showEtfs)
    }

    @Test
    fun pullToRefreshForcesFreshPricesAndEndsRefreshing() = runTest {
        val vm = market.vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        market.price = BigDecimal("20")
        vm.refresh()
        assertEquals(true, market.quoteCalls.last().second)
        assertEquals(0, BigDecimal("160").compareTo(vm.state.value.totals?.value))
        assertFalse(vm.state.value.refreshing)
    }

    @Test
    fun offlineShowsCachedPricesAsStale() = runTest {
        market.error = "offline"
        val vm = market.vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertTrue(vm.state.value.pricesStale)
        assertEquals(java.time.Instant.EPOCH, vm.state.value.pricesAt)
    }

    @Test
    fun deletingAPositionUpdatesTheList() = runTest {
        val vm = market.vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        positions.delete(2)
        assertEquals(listOf("AAA"), vm.state.value.stocks.map { it.ticker })
    }

    @Test
    fun noPositionsShowsTheEmptyState() = runTest {
        val vm = PortfolioViewModel(TestPositions(), TestEpisodes(), market)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertFalse(vm.state.value.hasPositions)
        assertTrue(market.quoteCalls.isEmpty())
    }
}
