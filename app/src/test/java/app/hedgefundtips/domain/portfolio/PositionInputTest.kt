package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PositionInputTest {
    @Test
    fun acceptsDutchCommaDotAndThousands() {
        assertEquals(BigDecimal("12.5"), parseAmount("12,5"))
        assertEquals(BigDecimal("12.5"), parseAmount(" 12.5 "))
        assertEquals(BigDecimal("1234.56"), parseAmount("1.234,56"))
        assertEquals(BigDecimal("7"), parseAmount("7"))
        assertEquals(BigDecimal("1.25"), parseAmount("1.25"))
        assertEquals(BigDecimal("1.2345"), parseAmount("1.2345"))
        assertEquals(BigDecimal("0.125"), parseAmount("0.125"))
        assertEquals(BigDecimal("1000.00"), parseAmount("1.000,00"))
        assertEquals(BigDecimal("1234567.8"), parseAmount("1.234.567,8"))
    }

    @Test
    fun rejectsNegativesExponentsAndText() {
        val refused = listOf(
            "", "-1", "1e5", "abc", "1,2,3", ",5",
            "1,234.56", "1.000", "12.500.000", "1.5,3", "1.2.3,4", "1234.567,8",
        )
        refused.forEach {
            assertNull(it, parseAmount(it))
        }
    }

    @Test
    fun currencyIsUppercasedExceptPence() {
        assertEquals("USD", parseCurrency("usd"))
        assertEquals("GBp", parseCurrency("GBp"))
        assertEquals("GBX", parseCurrency("GBX"))
        assertNull(parseCurrency("EU"))
        assertNull(parseCurrency("EURO"))
    }

    @Test
    fun validationRules() {
        val ok = validatePositionInput("12,5", "0", "eur")
        assertEquals(PositionAmounts(BigDecimal("12.5"), BigDecimal("0"), "EUR"), ok.amounts)
        assertEquals(emptySet<PositionInputError>(), ok.errors)

        val bad = validatePositionInput("0", "-2", "E")
        assertNull(bad.amounts)
        assertEquals(
            setOf(PositionInputError.QUANTITY, PositionInputError.PRICE, PositionInputError.CURRENCY),
            bad.errors,
        )
    }

    @Test
    fun amountsAreShownBackWithAComma() {
        assertEquals("12,5", formatAmountInput(BigDecimal("12.50")))
        assertEquals("100", formatAmountInput(BigDecimal("100.00")))
    }
}
