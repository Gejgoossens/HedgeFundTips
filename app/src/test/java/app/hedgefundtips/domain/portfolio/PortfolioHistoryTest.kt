package app.hedgefundtips.domain.portfolio

import app.hedgefundtips.TestData.position
import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class PortfolioHistoryTest {
    private fun t(s: Long) = Instant.ofEpochSecond(s)

    private fun p(s: Long, price: String) = PricePoint(t(s), BigDecimal(price))

    private val fx = FxRates(mapOf("USD" to BigDecimal("0.5")))

    @Test
    fun sumsPositionsInEurWithLastKnownPrice() {
        val positions = listOf(position(1, "AAA", qty = "2"), position(2, "BBB", qty = "10", currency = "USD"))
        val series = mapOf(
            "AAA" to ("EUR" to listOf(p(1, "10"), p(2, "11"), p(3, "12"))),
            "BBB" to ("USD" to listOf(p(1, "4"), p(3, "6"))),
        )
        val values = PortfolioHistory.values(positions, series, fx)
        assertEquals(listOf(t(1), t(2), t(3)), values.map { it.first })
        // 2*10 + 10*4*0.5 = 40; 2*11 + 10*4*0.5 = 42; 2*12 + 10*6*0.5 = 54
        assertEquals(listOf("40.00", "42.00", "54.00"), values.map { it.second.toPlainString() })
    }

    @Test
    fun positionsWithoutSeriesOrRateAreLeftOut() {
        val positions = listOf(position(1, "AAA"), position(2, "CCC", currency = "CHF"), position(3, "DDD"))
        val series = mapOf(
            "AAA" to ("EUR" to listOf(p(1, "1"), p(2, "2"))),
            "CCC" to ("CHF" to listOf(p(1, "100"), p(2, "100"))),
        )
        assertEquals(
            listOf("10.00", "20.00"),
            PortfolioHistory.values(positions, series, fx).map { it.second.toPlainString() },
        )
    }

    @Test
    fun tooFewPointsGiveNoChart() {
        val series = mapOf("AAA" to ("EUR" to listOf(p(1, "1"))))
        assertEquals(emptyList<Any>(), PortfolioHistory.values(listOf(position(1, "AAA")), series, fx))
    }
}
