package app.hedgefundtips.domain.episodes

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldingMentionsTest {
    private val positions = listOf(position(1, "DEMO"), position(2, "BRK-B"), position(3, "TEST.AS"))

    @Test
    fun splitsHeldAndNewIdeas() {
        val ep = episode(1, "demo" to Sentiment.POSITIVE, "OTHER" to Sentiment.NEUTRAL, "BRK.B" to Sentiment.NEGATIVE)
        assertEquals(listOf(1L, 2L), HoldingMentions.mentioned(ep, positions).map { it.position.id })
        assertEquals(listOf("OTHER"), HoldingMentions.newIdeas(ep, positions).map { it.ticker })
    }

    @Test
    fun exchangeSuffixDoesNotMatter() {
        // Tom names the US listing; the owner may hold the European one (SymbolMatcher, #14).
        assertTrue(HoldingMentions.mentionsAnyHolding(episode(1, "TEST" to Sentiment.POSITIVE), positions))
        assertTrue(HoldingMentions.mentionsAnyHolding(episode(2, "test.as" to Sentiment.POSITIVE), positions))
        assertFalse(HoldingMentions.mentionsAnyHolding(episode(3, "TESTX" to Sentiment.POSITIVE), positions))
    }
}
