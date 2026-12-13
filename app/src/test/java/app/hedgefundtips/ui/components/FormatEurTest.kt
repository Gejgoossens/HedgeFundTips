package app.hedgefundtips.ui.components

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatEurTest {
    @Test
    fun dutchFormatting() = assertEquals("€ 48.210,40", formatEur(BigDecimal("48210.4")))

    @Test
    fun negativeUsesRealMinus() = assertEquals("€ −3,00", formatEur(BigDecimal("-3")))

    @Test
    fun signedChange() {
        assertEquals("+€ 12,30", formatEurSigned(BigDecimal("12.3")))
        assertEquals("−€ 4,00", formatEurSigned(BigDecimal("-4")))
        assertEquals("€ 0,00", formatEurSigned(BigDecimal("0.001")))
    }
}
