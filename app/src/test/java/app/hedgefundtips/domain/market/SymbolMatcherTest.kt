package app.hedgefundtips.domain.market

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolMatcherTest {
    @Test
    fun shareClassSpellingsMatch() {
        assertTrue(SymbolMatcher.matches("BRK.B", "BRK-B"))
        assertTrue(SymbolMatcher.matches("brk/b", " BRK.B "))
        assertFalse(SymbolMatcher.matches("BRK.A", "BRK.B"))
    }

    @Test
    fun exchangeSuffixIsIgnored() {
        assertTrue(SymbolMatcher.matches("ASML", "ASML.AS"))
        assertTrue(SymbolMatcher.matches("SAP.DE", "SAP"))
        assertTrue(SymbolMatcher.matches("SHEL.L", "SHEL.AS"))
        assertEquals("ASML", SymbolMatcher.key("asml.as"))
    }

    @Test
    fun shareClassIsNotMistakenForAnExchange() {
        assertEquals("BRK.B", SymbolMatcher.key("BRK-B"))
        assertEquals("RDS.A", SymbolMatcher.key("RDS.A"))
        assertFalse(SymbolMatcher.matches("BRK.B", "BRK"))
    }

    @Test
    fun differentTickersDoNotMatch() {
        assertFalse(SymbolMatcher.matches("AAPL", "AMZN"))
        assertFalse(SymbolMatcher.matches("ASM.AS", "ASML.AS"))
    }

    @Test
    fun barePeriodIsKept() {
        assertEquals(".AS", SymbolMatcher.key(".AS"))
    }

    @Test
    fun singleLetterExchangesAreDroppedButPreferredSharesAreKept() {
        // Pinned on purpose: London is common for the owner; a class-L share is not.
        assertTrue(SymbolMatcher.matches("SHEL.L", "SHEL"))
        assertTrue(SymbolMatcher.matches("SAP.F", "SAP"))
        assertEquals("XYZ.PR", SymbolMatcher.key("XYZ-PR"))
        assertFalse(SymbolMatcher.matches("XYZ.PR", "XYZ"))
    }
}
