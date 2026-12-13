package app.hedgefundtips.ui.positions

import androidx.lifecycle.SavedStateHandle
import app.hedgefundtips.TestData.position
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.InstrumentType
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionInputError
import app.hedgefundtips.domain.portfolio.PositionType
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

private class FakePositions(list: List<Position> = emptyList()) : PositionRepository {
    val flow = MutableStateFlow(list)

    override fun observePositions(): Flow<List<Position>> = flow

    override suspend fun add(position: Position): Long {
        flow.value = flow.value + position.copy(id = flow.value.size + 1L)
        return flow.value.size.toLong()
    }

    override suspend fun update(position: Position) {
        flow.value = flow.value.map { if (it.id == position.id) position else it }
    }

    override suspend fun delete(id: Long) {
        flow.value = flow.value.filterNot { it.id == id }
    }

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    override suspend fun merge(positions: List<Position>) = error("unused")
}

private class FakeMarket(
    private val searchResult: Result<List<Instrument>>,
    private val currencies: Map<String, String> = emptyMap(),
    private val gates: Map<String, CompletableDeferred<Unit>> = emptyMap(),
) : MarketRepository {
    val searches = mutableListOf<String>()
    val quoted = mutableListOf<List<String>>()

    override suspend fun search(query: String): Result<List<Instrument>> {
        searches += query
        return searchResult
    }

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> = error("unused")

    override suspend fun news(symbol: String): Cached<List<NewsItem>> = error("unused")

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> {
        quoted += symbols
        symbols.forEach { gates[it]?.await() }
        val quotes = symbols.associateWith {
            MarketQuote(it, BigDecimal("10"), null, currencies[it] ?: "USD", Instant.EPOCH)
        }
        return Cached(quotes, Instant.EPOCH)
    }

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> = error("unused")

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> = error("unused")
}

// Made-up instruments only (public repo).
private val demo = Instrument("DEMO", "Demo Corp", "NMS", InstrumentType.STOCK)
private val demoEtf = Instrument("DEMF.AS", "Demo ETF", "AMS", InstrumentType.ETF)
private val demoFuture = Instrument("DM=F", "Demo future", "CME", InstrumentType.OTHER)

@OptIn(ExperimentalCoroutinesApi::class)
class PositionFormViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun addVm(
        positions: FakePositions = FakePositions(),
        market: FakeMarket = FakeMarket(
            Result.success(emptyList()),
        ),
    ) = PositionFormViewModel(SavedStateHandle(), positions, market)

    @Test
    fun searchIsDebouncedAndOnlyShowsStocksAndEtfs() = runTest {
        val market = FakeMarket(Result.success(listOf(demo, demoEtf, demoFuture)))
        val vm = addVm(market = market)

        vm.onQueryChange("d")
        vm.onQueryChange("de")
        vm.onQueryChange("demo")
        advanceTimeBy(200)
        assertEquals(emptyList<String>(), market.searches)

        advanceTimeBy(500)
        assertEquals(listOf("demo"), market.searches)
        assertEquals(listOf(demo, demoEtf), vm.state.value.results)

        vm.select(demo)
        vm.clearSelection()
        assertEquals(listOf(demo, demoEtf), vm.state.value.results)
        assertEquals(listOf("demo"), market.searches)
    }

    @Test
    fun failedSearchIsShown() = runTest {
        val vm = addVm(market = FakeMarket(Result.failure(IOException("offline"))))
        vm.onQueryChange("demo")
        advanceTimeBy(500)
        assertTrue(vm.state.value.searchFailed)
        assertEquals(emptyList<Instrument>(), vm.state.value.results)
    }

    @Test
    fun pickingAnInstrumentFillsTheCurrencyFromItsQuote() = runTest {
        val market = FakeMarket(Result.success(emptyList()))
        val vm = addVm(market = market)
        vm.select(demo)
        assertEquals(demo, vm.state.value.selected)
        assertEquals("USD", vm.state.value.currency)
        assertEquals(listOf(listOf("DEMO")), market.quoted)
    }

    @Test
    fun aLateQuoteForAnInstrumentNoLongerSelectedIsIgnored() = runTest {
        val slowA = CompletableDeferred<Unit>()
        val market = FakeMarket(
            Result.success(emptyList()),
            currencies = mapOf("DEMO" to "GBp", "DEMF.AS" to "EUR"),
            gates = mapOf("DEMO" to slowA),
        )
        val vm = addVm(market = market)
        vm.select(demo)
        vm.clearSelection()
        vm.select(demoEtf)
        assertEquals("EUR", vm.state.value.currency)

        slowA.complete(Unit)
        assertEquals("EUR", vm.state.value.currency)
        assertEquals(demoEtf, vm.state.value.selected)
    }

    @Test
    fun invalidInputIsNotSaved() = runTest {
        val positions = FakePositions()
        val vm = addVm(positions)
        vm.save()
        assertTrue(PositionInputError.INSTRUMENT in vm.state.value.errors)

        vm.select(demo)
        vm.onQuantityChange("0")
        vm.onPriceChange("abc")
        vm.save()
        assertEquals(
            setOf(PositionInputError.QUANTITY, PositionInputError.PRICE),
            vm.state.value.errors,
        )
        assertFalse(vm.state.value.done)
        assertEquals(emptyList<Position>(), positions.flow.value)
    }

    @Test
    fun validInputIsSavedWithDutchDecimals() = runTest {
        val positions = FakePositions()
        val vm = addVm(positions)
        vm.select(demoEtf)
        vm.onQuantityChange("12,5")
        vm.onPriceChange("1.048,20")
        vm.onCurrencyChange("eur")
        vm.save()

        val saved = positions.flow.value.single()
        assertEquals("DEMF.AS", saved.ticker)
        assertEquals(PositionType.ETF, saved.type)
        assertEquals(BigDecimal("12.5"), saved.quantity)
        assertEquals(BigDecimal("1048.20"), saved.averageBuyPrice)
        assertEquals("EUR", saved.currency)
        assertTrue(vm.state.value.done)
    }

    @Test
    fun addingAnInstrumentThatIsAlreadyHeldShowsAnErrorInsteadOfSaving() = runTest {
        val existing = position(1, "DEMO").copy(exchange = "NYQ") // same ticker, other exchange string
        val positions = FakePositions(listOf(existing))
        val vm = addVm(positions)
        vm.select(demo)
        vm.onQuantityChange("1")
        vm.onPriceChange("2")
        vm.save()
        assertEquals(setOf(PositionInputError.ALREADY_HELD), vm.state.value.errors)
        assertFalse(vm.state.value.done)
        assertEquals(listOf(existing), positions.flow.value)

        vm.clearSelection()
        vm.select(demoEtf)
        vm.save()
        assertTrue(vm.state.value.done)
        assertEquals(2, positions.flow.value.size)
    }

    @Test
    fun editLoadsUpdatesAndDeletes() = runTest {
        val positions = FakePositions(listOf(position(7, "DEMO", qty = "3")))
        val vm = PositionFormViewModel(
            SavedStateHandle(mapOf(EDIT_TICKER_ARG to "DEMO")),
            positions,
            FakeMarket(Result.success(emptyList())),
        )
        assertEquals(FormMode.Edit, vm.state.value.mode)
        assertEquals("3", vm.state.value.quantity)
        vm.clearSelection()
        assertEquals("DEMO", vm.state.value.selected?.symbol)

        vm.onQuantityChange("4,5")
        vm.save()
        assertEquals(BigDecimal("4.5"), positions.flow.value.single().quantity)
        assertEquals(7L, positions.flow.value.single().id)

        val again = PositionFormViewModel(
            SavedStateHandle(mapOf(EDIT_TICKER_ARG to "DEMO")),
            positions,
            FakeMarket(Result.success(emptyList())),
        )
        again.delete()
        assertEquals(emptyList<Position>(), positions.flow.value)
        assertTrue(again.state.value.done)
    }

    @Test
    fun editingAPositionThatIsGoneSaysSo() = runTest {
        val vm = PositionFormViewModel(
            SavedStateHandle(mapOf(EDIT_TICKER_ARG to "GONE")),
            FakePositions(),
            FakeMarket(Result.success(emptyList())),
        )
        assertEquals(FormMode.NotFound, vm.state.value.mode)
        assertNull(vm.state.value.selected)
    }
}
