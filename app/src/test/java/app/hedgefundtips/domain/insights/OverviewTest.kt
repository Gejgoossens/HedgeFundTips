package app.hedgefundtips.domain.insights

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Made-up tickers only.
class OverviewTest {
    private val history = listOf(
        episode(1, "AAA" to Sentiment.POSITIVE, "NEW" to Sentiment.NEGATIVE),
        episode(2, "AAA" to Sentiment.NEGATIVE, "IDEA" to Sentiment.POSITIVE, "NEW" to Sentiment.POSITIVE),
        episode(3, "IDEA" to Sentiment.POSITIVE, "COLD" to Sentiment.NEGATIVE, "BBB.AS" to Sentiment.NEUTRAL),
    )

    @Test
    fun eachHoldingGetsTomsLatestMentionWithItsChange() {
        val views = Overview.holdings(listOf(position(1, "AAA"), position(2, "BBB"), position(3, "ZZZ")), history)
        val aaa = views[0].latest!!
        assertEquals(2, aaa.episodeNumber)
        assertEquals(Sentiment.NEGATIVE, aaa.mention.sentiment)
        assertEquals(Sentiment.POSITIVE, aaa.change.previous?.sentiment)
        assertEquals(3, views[1].latest?.episodeNumber) // BBB matches BBB.AS
        assertNull(views[2].latest)
    }

    @Test
    fun twoPositionsWithTheSameRootCountOnce() {
        val views = Overview.holdings(listOf(position(1, "AAA"), position(2, "AAA.AS")), history)
        assertEquals(1, views.size)
    }

    @Test
    fun ideasAreUnheldTickersTomWasLastPositiveOnNewestFirst() {
        val ideas = Overview.ideas(listOf(position(1, "AAA")), history)
        assertEquals(listOf("IDEA", "NEW"), ideas.map { it.mention.ticker })
        assertEquals(listOf(3, 2), ideas.map { it.episodeNumber })
        assertEquals(listOf(2, 2), ideas.map { it.times })
    }

    @Test
    fun ideasOnlyLookAtRecentEpisodes() {
        val old = episode(1, "OLD" to Sentiment.POSITIVE)
        val recent = (2..(1 + Overview.RECENT_EPISODES)).map { episode(it) }
        assertEquals(emptyList<Idea>(), Overview.ideas(emptyList(), listOf(old) + recent))
    }
}
