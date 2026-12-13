package app.hedgefundtips.domain.market

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SectorsTest {
    @Test
    fun chipMakerBelongsToTechnologyAndSemiconductors() {
        assertEquals(setOf("technology", "semiconductors"), Sectors.forHolding("Technology", "Semiconductors"))
        assertEquals(
            setOf("technology", "semiconductors"),
            Sectors.forHolding("Technology", "Semiconductor Equipment & Materials"),
        )
    }

    @Test
    fun yahooSectorsMapToPipelineNames() {
        assertEquals(setOf("financials", "banks"), Sectors.forHolding("Financial Services", "Banks - Regional"))
        assertEquals(
            setOf("consumer discretionary", "autos"),
            Sectors.forHolding("Consumer Cyclical", "Auto Manufacturers"),
        )
        assertEquals(setOf("healthcare", "biotech"), Sectors.forHolding("Healthcare", "Biotechnology"))
        assertEquals(setOf("healthcare", "pharma"), Sectors.forHolding("Healthcare", "Drug Manufacturers - General"))
        assertEquals(setOf("industrials", "defense"), Sectors.forHolding("Industrials", "Aerospace & Defense"))
        assertEquals(setOf("materials", "gold"), Sectors.forHolding("Basic Materials", "Gold"))
        assertEquals(setOf("energy", "oil & gas"), Sectors.forHolding("Energy", "Oil & Gas Integrated"))
        assertEquals(setOf("real estate"), Sectors.forHolding("Real Estate", "REIT - Industrial"))
        assertEquals(setOf("consumer staples"), Sectors.forHolding("Consumer Defensive", "Beverages - Brewers"))
    }

    @Test
    fun etfWithoutSectorBelongsNowhere() {
        assertEquals(emptySet<String>(), Sectors.forHolding(null, null))
        assertEquals(emptySet<String>(), Sectors.forHolding("Unknown", "Something new"))
    }

    @Test
    fun signalNamesAreNormalised() {
        assertEquals("semiconductors", Sectors.normalize(" Semis "))
        assertEquals("semiconductors", Sectors.normalize("chips"))
        assertEquals("technology", Sectors.normalize("Tech"))
        assertEquals("oil & gas", Sectors.normalize("oil  and gas"))
        assertEquals("energy", Sectors.normalize("energy"))
    }

    @Test
    fun signalTouchesHoldingOnBroadOrSpecificSector() {
        assertTrue(Sectors.touches("semiconductors", "Technology", "Semiconductors"))
        assertTrue(Sectors.touches("tech", "Technology", "Semiconductors"))
        assertTrue(Sectors.touches("banks", "Financial Services", "Banks - Diversified"))
        assertFalse(Sectors.touches("semiconductors", "Technology", "Software - Infrastructure"))
        assertFalse(Sectors.touches("energy", null, null))
    }
}
