package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment.NEGATIVE
import app.hedgefundtips.domain.episodes.Sentiment.NEUTRAL
import app.hedgefundtips.domain.episodes.Sentiment.POSITIVE
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadwindsTest {
    // Made-up positions.
    private fun held(ticker: String) =
        Position(0, ticker, "X", ticker, PositionType.STOCK, BigDecimal.ONE, BigDecimal.ONE, "EUR")

    private val positions = listOf(held("AAA"), held("CHIP"), held("BRK-B"))
    private val sectors = listOf(
        HoldingSector("AAA", "Technology", "Semiconductors"),
        HoldingSector("CHIP", "Technology", "Semiconductors"),
        HoldingSector("BRK-B", "Financial Services", "Insurance - Diversified"),
    )
    private val chipsDown = SectorSignal("semis", NEGATIVE, "zwak")

    @Test
    fun negativeTickerMentionIsAHeadwind() {
        val ep = episode(1, "AAA" to NEGATIVE, "BRK.B" to POSITIVE, "NOTHELD" to NEGATIVE)
        assertEquals(listOf(Headwind("AAA")), Headwinds.find(ep, positions, sectors))
    }

    @Test
    fun negativeSectorTouchesHoldingsNotAlreadyNamed() {
        val ep = episode(1, "AAA" to NEGATIVE, sectors = listOf(chipsDown))
        assertEquals(listOf(Headwind("AAA"), Headwind("CHIP", "semis")), Headwinds.find(ep, positions, sectors))
    }

    @Test
    fun positiveOrNeutralIsNoHeadwind() {
        val ep = episode(
            1,
            "AAA" to POSITIVE,
            "CHIP" to NEUTRAL,
            sectors = listOf(SectorSignal("insurance", POSITIVE, "goed")),
        )
        assertEquals(emptyList<Headwind>(), Headwinds.find(ep, positions, sectors))
    }

    @Test
    fun noPositionsNoHeadwinds() {
        assertEquals(emptyList<Headwind>(), Headwinds.find(episode(1, "AAA" to NEGATIVE), emptyList(), emptyList()))
    }

    @Test
    fun hasNegativeSector() {
        assertTrue(Headwinds.hasNegativeSector(episode(1, sectors = listOf(chipsDown))))
        assertFalse(Headwinds.hasNegativeSector(episode(1, "AAA" to NEGATIVE)))
    }
}
