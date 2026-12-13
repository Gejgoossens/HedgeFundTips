package app.hedgefundtips.data.portfolio

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val c = Converters()

    @Test
    fun bigDecimalRoundTripsExactly() {
        val v = BigDecimal("0.1234567890123456789")
        assertEquals(v, c.stringToBigDecimal(c.bigDecimalToString(v)))
        assertEquals("1000000000", c.bigDecimalToString(BigDecimal("1E+9")))
    }
}
