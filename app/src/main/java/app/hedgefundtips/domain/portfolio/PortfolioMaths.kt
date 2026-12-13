package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** All amounts in EUR, rounded to cents. [returnPercent] is null when cost is zero. */
/** [dayChange] is null when there is no previous close. */
data class PositionValuation(
    val position: Position,
    val value: BigDecimal,
    val cost: BigDecimal,
    val returnAbsolute: BigDecimal,
    val returnPercent: BigDecimal?,
    val dayChange: BigDecimal?,
)

/** A position is either valued, or has no price (no quote or no FX rate) and stays out of totals. */
sealed interface PositionResult {
    val position: Position

    data class Valued(val valuation: PositionValuation) : PositionResult {
        override val position: Position get() = valuation.position
    }

    data class NoPrice(override val position: Position) : PositionResult
}

data class PortfolioTotals(
    val value: BigDecimal,
    val cost: BigDecimal,
    val returnAbsolute: BigDecimal,
    val returnPercent: BigDecimal?,
    val dayChange: BigDecimal,
    val dayChangePercent: BigDecimal?,
    val pricedCount: Int,
    val noPriceCount: Int,
)

data class Portfolio(val results: List<PositionResult>, val totals: PortfolioTotals)

object PortfolioMaths {
    private val HUNDRED = BigDecimal(100)

    fun valuate(position: Position, quote: Quote?, fx: FxRates): PositionResult {
        val valueEur = quote?.let { fx.toEur(Money(it.price, it.currency)) }?.multiply(position.quantity)
        val costEur = fx.toEur(Money(position.averageBuyPrice, position.currency))?.multiply(position.quantity)
        if (quote == null || valueEur == null || costEur == null) return PositionResult.NoPrice(position)

        val dayChange = quote.previousClose?.let { prev ->
            fx.toEur(Money(quote.price.subtract(prev), quote.currency))?.multiply(position.quantity)
        }
        val value = valueEur.eur()
        val cost = costEur.eur()
        val gain = value.subtract(cost)
        return PositionResult.Valued(
            PositionValuation(position, value, cost, gain, percent(gain, cost), dayChange?.eur()),
        )
    }

    fun portfolio(positions: List<Position>, quotes: Map<String, Quote>, fx: FxRates): Portfolio {
        val results = positions.map { valuate(it, quotes[it.ticker], fx) }
        val valued = results.filterIsInstance<PositionResult.Valued>().map { it.valuation }
        val value = valued.sumOf { it.value }
        val cost = valued.sumOf { it.cost }
        val gain = value.subtract(cost)
        val dayChange = valued.mapNotNull { it.dayChange }.sumOf { it }
        // Value a day ago = today's value minus today's change, for the positions that have a day change.
        val valueWithDay = valued.filter { it.dayChange != null }.sumOf { it.value }
        val totals = PortfolioTotals(
            value = value,
            cost = cost,
            returnAbsolute = gain,
            returnPercent = percent(gain, cost),
            dayChange = dayChange,
            dayChangePercent = percent(dayChange, valueWithDay.subtract(dayChange)),
            pricedCount = valued.size,
            noPriceCount = results.size - valued.size,
        )
        return Portfolio(results, totals)
    }

    private fun percent(part: BigDecimal, base: BigDecimal): BigDecimal? = if (base.signum() == 0) {
        null
    } else {
        part.multiply(HUNDRED).divide(base, MathContext.DECIMAL128).setScale(2, RoundingMode.HALF_UP)
    }
}
