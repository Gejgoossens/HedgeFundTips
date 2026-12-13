package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.PortfolioMaths
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.domain.portfolio.Quote
import app.hedgefundtips.ui.today.MarketSnapshot
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortfolioStateTest {
    // Made-up positions: one priced, one without a quote, one ETF.
    private val positions = listOf(
        position(1, "PRICED", qty = "2"),
        position(2, "NOPRICE", qty = "100"),
        position(3, "ETF1", type = PositionType.ETF),
    )
    private val portfolio = PortfolioMaths.portfolio(
        positions,
        mapOf("PRICED" to Quote(BigDecimal("5"), null, "EUR"), "ETF1" to Quote(BigDecimal("1"), null, "EUR")),
        FxRates(emptyMap()),
    )

    @Test
    fun unpricedHoldingIsShownLastWithoutAValue() {
        val state = portfolioState(positions, null, MarketSnapshot(portfolio), HoldingFilter.All, refreshing = false)
        assertEquals(listOf("PRICED", "NOPRICE"), state.stocks.map { it.ticker })
        assertNull(state.stocks[1].value)
        assertNull(state.stocks[1].dayChange)
        assertEquals(1, state.totals?.noPriceCount)
        assertEquals(listOf("ETF1"), state.etfs.map { it.ticker })
    }

    @Test
    fun beforeTheFirstLoadEveryHoldingIsListedWithoutValues() {
        val state = portfolioState(positions, null, MarketSnapshot(), HoldingFilter.All, refreshing = true)
        assertEquals(2, state.stocks.size)
        assertNull(state.totals)
        assertEquals(true, state.refreshing)
    }

    @Test
    fun totalsForAnOlderSetOfHoldingsAreHidden() {
        val afterAdd = positions + position(4, "NEW")
        val state = portfolioState(afterAdd, null, MarketSnapshot(portfolio), HoldingFilter.All, refreshing = false)
        assertNull(state.totals)
        assertEquals(3, state.stocks.size)
    }
}
