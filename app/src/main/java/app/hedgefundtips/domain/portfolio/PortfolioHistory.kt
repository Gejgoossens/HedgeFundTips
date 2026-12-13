package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import java.time.Instant

/** One price at a time, in the currency of the instrument's quote. */
data class PricePoint(val time: Instant, val price: BigDecimal)

/**
 * Portfolio value over time for the Today chart, in EUR at today's FX rates.
 * Uses the times of the longest series; each position counts with its last known price at or before that time.
 * Positions without a series or FX rate are left out, as in the totals. Fewer than two points gives an empty list.
 */
object PortfolioHistory {
    fun values(
        positions: List<Position>,
        series: Map<String, Pair<String, List<PricePoint>>>,
        fx: FxRates,
    ): List<Pair<Instant, BigDecimal>> {
        val times = series.values.maxByOrNull { it.second.size }?.second?.map { it.time }.orEmpty()
        val priced = positions.mapNotNull { position ->
            val (currency, points) = series[position.ticker] ?: (null to emptyList<PricePoint>())
            val eurPerUnit = currency?.let { fx.toEur(Money(BigDecimal.ONE, it)) }
            if (points.isEmpty() || eurPerUnit == null) {
                null
            } else {
                position.quantity.multiply(eurPerUnit) to points.sortedBy { it.time }
            }
        }
        if (times.size < 2 || priced.isEmpty()) return emptyList()
        return times.map { time ->
            val total = priced.sumOf { (factor, points) ->
                val price = points.lastOrNull { !it.time.isAfter(time) }?.price ?: points.first().price
                price.multiply(factor)
            }
            time to total.eur()
        }
    }
}
