package app.hedgefundtips.ui.portfolio

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.components.Sentiment as UiSentiment
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Made-up tickers only.
class OverviewStateTest {
    private val positions = listOf(
        position(1, "DOWN"),
        position(2, "UP"),
        position(3, "FLAT"),
        position(4, "QUIET"),
        position(5, "OLDUP"),
    )
    private val history = listOf(
        episode(1, "DOWN" to Sentiment.POSITIVE, "OLDUP" to Sentiment.POSITIVE),
        episode(2, "DOWN" to Sentiment.NEGATIVE, "UP" to Sentiment.POSITIVE, "FLAT" to Sentiment.NEUTRAL),
        episode(3, "IDEA" to Sentiment.POSITIVE),
    )
    private val rows =
        listOf(HoldingRow(1, "DOWN", "Down", BigDecimal("100"), BigDecimal("1"), BigDecimal("-7.5"), false))

    @Test
    fun holdingsAreGroupedByTomsLatestView() {
        val state = overviewState(positions, history, rows)
        assertEquals(listOf("DOWN"), state.negative.map { it.ticker })
        assertEquals(listOf("UP", "OLDUP"), state.positive.map { it.ticker })
        assertEquals(listOf("FLAT"), state.neutral.map { it.ticker })
        assertEquals(listOf("QUIET"), state.notMentioned.map { it.ticker })
        assertEquals(listOf("IDEA"), state.ideas.map { it.ticker })
    }

    @Test
    fun aRowCarriesReturnAndTheEarlierViewWhenItChanged() {
        val state = overviewState(positions, history, rows)
        val down = state.negative.single()
        assertEquals(BigDecimal("-7.5"), down.returnPercent)
        assertEquals(UiSentiment.Positive, down.wasSentiment)
        assertEquals(2, down.episodeNumber)
        assertNull(state.positive.first().wasSentiment)
        assertNull(state.positive.first().returnPercent)
    }

    @Test
    fun noHoldingsMeansNoGroups() {
        assertEquals(false, overviewState(emptyList(), history, emptyList()).hasHoldings)
    }
}
