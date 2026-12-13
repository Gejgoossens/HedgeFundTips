package app.hedgefundtips.ui.components

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattingTest {
    @Test
    fun positiveGetsPlus() = assertEquals("+1.25%", formatSigned(BigDecimal("1.254"), suffix = "%"))

    @Test
    fun negativeGetsRealMinus() = assertEquals("−0.40", formatSigned(BigDecimal("-0.4")))

    @Test
    fun zeroHasNoSign() = assertEquals("0.00", formatSigned(BigDecimal.ZERO))

    @Test
    fun tinyNegativeRoundingToZeroHasNoSign() {
        assertEquals("0.00", formatSigned(BigDecimal("-0.001")))
        assertEquals(Direction.Flat, directionOf(BigDecimal("-0.001")))
    }

    @Test
    fun directions() {
        assertEquals(Direction.Up, directionOf(BigDecimal("0.01")))
        assertEquals(Direction.Down, directionOf(BigDecimal("-0.01")))
    }

    @Test
    fun chartPointsInvertYAndSpreadX() {
        val points = chartPoints(listOf(1f, 3f, 2f), width = 100f, height = 10f)
        assertEquals(listOf(0f, 50f, 100f), points.map { it.x })
        assertEquals(listOf(10f, 0f, 5f), points.map { it.y })
    }

    @Test
    fun flatSeriesIsDrawnInTheMiddle() {
        assertTrue(chartPoints(listOf(2f, 2f), 10f, 10f).all { it.y == 5f })
    }

    @Test
    fun tooFewValuesGiveNoLine() = assertTrue(chartPoints(listOf(1f), 10f, 10f).isEmpty())
}
