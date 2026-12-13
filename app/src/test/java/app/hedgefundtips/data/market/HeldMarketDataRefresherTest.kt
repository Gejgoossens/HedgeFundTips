package app.hedgefundtips.data.market

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePositions(private val list: List<Position>) : PositionRepository {
    override fun observePositions(): Flow<List<Position>> = flowOf(list)

    override suspend fun add(position: Position): Long = error("unused")

    override suspend fun update(position: Position) = error("unused")

    override suspend fun delete(id: Long) = error("unused")

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    override suspend fun merge(positions: List<Position>) = error("unused")
}

private class RecordingMarket(private val quoteError: String? = null) : MarketRepository {
    val quoteCalls = mutableListOf<List<String>>()
    val fxCalls = mutableListOf<Set<String>>()

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> {
        quoteCalls += symbols
        val quotes = symbols.associateWith { MarketQuote(it, BigDecimal.ONE, null, "GBp", Instant.EPOCH) }
        return Cached(quotes, Instant.EPOCH, quoteError)
    }

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> = error("unused")

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> {
        fxCalls += currencies
        return Cached(FxRates(emptyMap()), Instant.EPOCH)
    }

    override suspend fun search(query: String): Result<List<Instrument>> = error("unused")

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> = error("unused")

    override suspend fun news(symbol: String): Cached<List<NewsItem>> = error("unused")
}

class HeldMarketDataRefresherTest {
    // Made-up positions; quantities and prices must never reach the market repository.
    private fun position(ticker: String, currency: String) =
        Position(0, ticker, "X", "Demo", PositionType.STOCK, BigDecimal("7"), BigDecimal("3.5"), currency)

    @Test
    fun sendsOnlyTickersAndTheUnionOfCurrencies() = runTest {
        val market = RecordingMarket()
        val ok = HeldMarketDataRefresher(
            FakePositions(listOf(position("AAA", "USD"), position("BBB.L", "EUR"))),
            market,
        )
            .refresh()
        assertTrue(ok)
        assertEquals(listOf(listOf("AAA", "BBB.L")), market.quoteCalls)
        assertEquals(listOf(setOf("USD", "EUR", "GBp")), market.fxCalls)
    }

    @Test
    fun emptyPortfolioCallsNothing() = runTest {
        val market = RecordingMarket()
        assertTrue(HeldMarketDataRefresher(FakePositions(emptyList()), market).refresh())
        assertTrue(market.quoteCalls.isEmpty() && market.fxCalls.isEmpty())
    }

    @Test
    fun reportsAFailedRefresh() = runTest {
        val market = RecordingMarket(quoteError = "offline")
        assertFalse(HeldMarketDataRefresher(FakePositions(listOf(position("AAA", "USD"))), market).refresh())
    }
}
