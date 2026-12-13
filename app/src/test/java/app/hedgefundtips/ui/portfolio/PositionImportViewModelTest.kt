package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.TestData.position
import app.hedgefundtips.data.system.TextFileReader
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.fakes.TestPositions
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PositionImportViewModelTest {
    private class FakeReader(private val files: Map<String, String>) : TextFileReader {
        override suspend fun read(uri: String): String? = files[uri]
    }

    // Made-up positions only.
    private val files = mapOf(
        "good" to "ticker;quantity;average_price;currency\nAAA;2;10;EUR\nBBB;x;1;EUR\nCCC;1;5,5;USD",
        "wrong" to "symbol;amount\nAAA;1",
        "minimal" to "ticker;quantity;average_price;currency\nHELD;5;2;EUR",
        "again" to "ticker;exchange;quantity;average_price;currency\nHELD;;3;1;EUR\nNEW;X;1;1;EUR\nNEW;X;2;1;EUR",
    )
    private val positions =
        TestPositions(
            listOf(position(7, "HELD", PositionType.ETF, qty = "1").copy(exchange = "NMS", name = "Held Fund")),
        )
    private val vm = PositionImportViewModel(FakeReader(files), positions)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun goodLinesAreMergedAndSkippedLinesReported() = runTest {
        vm.import("good")
        assertEquals(ImportOutcome.Imported(2, listOf(3)), vm.state.value)
        assertEquals(listOf("AAA", "CCC"), positions.merged.map { it.ticker })
        assertEquals(BigDecimal("5.5"), positions.merged[1].averageBuyPrice)
    }

    @Test
    fun aHeldTickerKeepsItsExchangeAndARepeatedRowCountsOnce() = runTest {
        vm.import("again")
        assertEquals(ImportOutcome.Imported(2, emptyList()), vm.state.value)
        assertEquals(listOf("HELD" to "NMS", "NEW" to "X"), positions.merged.map { it.ticker to it.exchange })
        assertEquals(BigDecimal("2"), positions.merged[1].quantity)
    }

    @Test
    fun aMinimalFileKeepsTheHeldNameAndType() = runTest {
        vm.import("minimal")
        val held = positions.merged.single()
        assertEquals("Held Fund" to PositionType.ETF, held.name to held.type)
        assertEquals(BigDecimal("5"), held.quantity)
        assertEquals(listOf(7L), positions.flow.value.map { it.id }) // overwritten, not doubled
    }

    @Test
    fun anUnreadableOrWrongFileImportsNothing() = runTest {
        vm.import("missing")
        assertEquals(ImportOutcome.Unreadable, vm.state.value)
        vm.import("wrong")
        assertEquals(ImportOutcome.Unreadable, vm.state.value)
        assertEquals(emptyList<Any>(), positions.merged)
    }
}
