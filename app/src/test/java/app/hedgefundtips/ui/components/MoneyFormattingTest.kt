package app.hedgefundtips.ui.components

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormattingTest {
    @Test
    fun moneyUsesDutchFormattingAndTheCurrencyCode() {
        assertEquals("USD 1.234,56", formatMoney(BigDecimal("1234.555"), "USD"))
        assertEquals("€ 48,10", formatMoney(BigDecimal("48.1"), "EUR"))
        assertEquals("GBp 512,00", formatMoney(BigDecimal("512"), "GBp"))
        assertEquals("USD −3,50", formatMoney(BigDecimal("-3.5"), "USD"))
    }

    @Test
    fun compactPicksTheStepAfterRounding() {
        assertEquals("USD 123,5B", formatCompact(BigDecimal("123456789012"), "USD"))
        assertEquals("€ 999,9M", formatCompact(BigDecimal("999940000"), "EUR"))
        assertEquals("€ 1B", formatCompact(BigDecimal("999960000"), "EUR"))
        assertEquals("2,5T", formatCompact(BigDecimal("2.5E12"), null))
        assertEquals("USD −1,2M", formatCompact(BigDecimal("-1200000"), "USD"))
        assertEquals("GBp 950", formatCompact(BigDecimal("950"), "GBp"))
    }

    @Test
    fun decimalsWithAndWithoutFraction() {
        assertEquals("24,5", formatDecimal(BigDecimal("24.51"), 1))
        assertEquals("12,5", formatDecimal(BigDecimal("12.5000"), 4))
        assertEquals("1.235", formatDecimal(BigDecimal("1234.6"), 0))
        assertEquals("0", formatDecimal(BigDecimal("0.004"), 2))
    }
}
