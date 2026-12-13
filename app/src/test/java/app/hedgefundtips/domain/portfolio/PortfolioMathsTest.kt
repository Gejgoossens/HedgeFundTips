package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortfolioMathsTest {
    private val fx = FxRates(mapOf("USD" to BigDecimal("0.90"), "GBP" to BigDecimal("1.20")))

    private fun d(s: String) = BigDecimal(s)

    private fun pos(ticker: String, qty: String, avg: String, cur: String) =
        Position(1, ticker, "X", "Demo $ticker", PositionType.STOCK, d(qty), d(avg), cur)

    private fun valued(r: PositionResult) = (r as PositionResult.Valued).valuation

    @Test
    fun eurPosition() {
        val v = valued(PortfolioMaths.valuate(pos("AAA", "10", "100", "EUR"), Quote(d("110"), d("108"), "EUR"), fx))
        assertEquals(d("1100.00"), v.value)
        assertEquals(d("1000.00"), v.cost)
        assertEquals(d("100.00"), v.returnAbsolute)
        assertEquals(d("10.00"), v.returnPercent)
        assertEquals(d("20.00"), v.dayChange)
    }

    @Test
    fun usdPositionConvertsToEur() {
        val v = valued(PortfolioMaths.valuate(pos("BBB", "10", "100", "USD"), Quote(d("120"), d("100"), "USD"), fx))
        assertEquals(d("1080.00"), v.value)
        assertEquals(d("900.00"), v.cost)
        assertEquals(d("180.00"), v.dayChange)
    }

    @Test
    fun pencePriceIsDividedBy100() {
        // Quote 250 GBp = 2.50 GBP = 3.00 EUR; bought at 2.00 GBP (stored in GBP).
        val v = valued(PortfolioMaths.valuate(pos("CCC", "100", "2.00", "GBP"), Quote(d("250"), d("240"), "GBp"), fx))
        assertEquals(d("300.00"), v.value)
        assertEquals(d("240.00"), v.cost)
        assertEquals(d("12.00"), v.dayChange)
    }

    @Test
    fun penceBuyPriceAlsoNormalised() {
        val v = valued(PortfolioMaths.valuate(pos("CCC", "100", "200", "GBX"), Quote(d("250"), null, "GBX"), fx))
        assertEquals(d("300.00"), v.value)
        assertEquals(d("240.00"), v.cost)
        assertNull(v.dayChange)
    }

    @Test
    fun roundsHalfUpToCents() {
        // 3 x 0.335 USD x 0.90 = 0.90405 -> 0.90 ; 1 x 0.555 EUR -> 0.56
        val a = valued(PortfolioMaths.valuate(pos("A", "3", "0.1", "USD"), Quote(d("0.335"), null, "USD"), fx))
        assertEquals(d("0.90"), a.value)
        val b = valued(PortfolioMaths.valuate(pos("B", "1", "0.1", "EUR"), Quote(d("0.555"), null, "EUR"), fx))
        assertEquals(d("0.56"), b.value)
    }

    @Test
    fun missingQuoteIsNoPrice() {
        assertTrue(PortfolioMaths.valuate(pos("A", "1", "1", "EUR"), null, fx) is PositionResult.NoPrice)
    }

    @Test
    fun missingFxRateIsNoPrice() {
        val r = PortfolioMaths.valuate(pos("A", "1", "1", "CHF"), Quote(d("2"), null, "CHF"), fx)
        assertTrue(r is PositionResult.NoPrice)
    }

    @Test
    fun zeroCostHasNoReturnPercent() {
        val v = valued(PortfolioMaths.valuate(pos("A", "5", "0", "EUR"), Quote(d("10"), null, "EUR"), fx))
        assertEquals(d("50.00"), v.returnAbsolute)
        assertNull(v.returnPercent)
    }

    @Test
    fun emptyPortfolio() {
        val p = PortfolioMaths.portfolio(emptyList(), emptyMap(), fx)
        assertEquals(d("0"), p.totals.value)
        assertNull(p.totals.returnPercent)
        assertNull(p.totals.dayChangePercent)
        assertEquals(0, p.totals.pricedCount)
        assertEquals(0, p.totals.noPriceCount)
    }

    @Test
    fun totalsSkipUnpricedAndCountThem() {
        val positions = listOf(
            pos("AAA", "10", "100", "EUR"),
            pos("BBB", "10", "100", "USD"),
            pos("ZZZ", "10", "100", "EUR"),
        )
        val quotes = mapOf(
            "AAA" to Quote(d("110"), d("100"), "EUR"),
            "BBB" to Quote(d("120"), d("100"), "USD"),
        )
        val t = PortfolioMaths.portfolio(positions, quotes, fx).totals
        assertEquals(d("2180.00"), t.value)
        assertEquals(d("1900.00"), t.cost)
        assertEquals(d("280.00"), t.returnAbsolute)
        assertEquals(d("14.74"), t.returnPercent)
        assertEquals(d("280.00"), t.dayChange)
        assertEquals(d("14.74"), t.dayChangePercent)
        assertEquals(2, t.pricedCount)
        assertEquals(1, t.noPriceCount)
    }
}
