package app.hedgefundtips.ui.episodes

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment as DomainSentiment
import app.hedgefundtips.ui.components.Sentiment
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeStatesTest {
    private val positions = listOf(position(1, "AAA"))

    @Test
    fun rowsNewestFirstWithHoldingMark() {
        val rows = episodeRows(listOf(episode(1, "AAA" to DomainSentiment.POSITIVE), episode(2)), positions)
        assertEquals(listOf(2, 1), rows.map { it.number })
        assertEquals(listOf(false, true), rows.map { it.mentionsHolding })
    }

    @Test
    fun detailSplitsHoldingsAndNewIdeas() {
        val ep = episode(5, "AAA" to DomainSentiment.NEGATIVE, "NEW" to DomainSentiment.UNKNOWN)
        val detail = episodeDetail(ep, positions)
        assertEquals(listOf("AAA"), detail.yourHoldings.map { it.ticker })
        assertEquals("Name AAA", detail.yourHoldings.single().name)
        assertEquals(Sentiment.Negative, detail.yourHoldings.single().sentiment)
        assertEquals(listOf("NEW"), detail.newIdeas.map { it.ticker })
        assertEquals(Sentiment.Neutral, detail.newIdeas.single().sentiment)
        assertEquals(3, detail.summary.size)
    }

    @Test
    fun onlyWebLinksAreKept() {
        assertEquals("https://example.com/5/", episodeDetail(episode(5), positions).url)
        assertEquals("", episodeDetail(episode(5).copy(url = "intent://evil"), positions).url)
    }
}
