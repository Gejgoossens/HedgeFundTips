package app.hedgefundtips.ui.episodes

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.domain.episodes.Sentiment as DomainSentiment
import app.hedgefundtips.ui.components.Sentiment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MentionStateTest {
    private val positions = listOf(position(1, "AAA.AS"))
    private val older = episode(4, "AAA" to DomainSentiment.POSITIVE)
    private val withDetail = episode(5, "BBB" to DomainSentiment.NEUTRAL, "AAA" to DomainSentiment.NEGATIVE).let {
        it.copy(
            tickers = it.tickers.map { t ->
                if (t.ticker == "AAA") t.copy(detailNl = "Meer.", quote = "Careful here.", timestamp = "12:34") else t
            },
        )
    }

    @Test
    fun showsTheMentionWithDetailNameAndEarlierView() {
        val detail = requireNotNull(mentionDetail(5, "AAA", listOf(withDetail, older), positions))
        assertEquals("AAA", detail.ticker)
        assertEquals("Name AAA.AS", detail.name)
        assertEquals("Aflevering 5", detail.episodeTitle)
        assertEquals(Sentiment.Negative, detail.sentiment)
        assertEquals(Sentiment.Positive, detail.wasSentiment)
        assertEquals("Notitie AAA", detail.note)
        assertEquals(listOf("Meer.", "Careful here.", "12:34"), listOf(detail.detail, detail.quote, detail.timestamp))
        assertTrue(detail.hasMore)
    }

    @Test
    fun matchesTheTickerWhateverTheExchangeSuffix() {
        assertEquals("AAA", mentionDetail(5, "AAA.AS", listOf(withDetail), positions)?.ticker)
    }

    @Test
    fun anOlderEpisodeWithoutDetailHasOnlyTheNote() {
        val detail = requireNotNull(mentionDetail(4, "AAA", listOf(withDetail, older), positions))
        assertNull(detail.wasSentiment)
        assertNull(detail.detail)
        assertFalse(detail.hasMore)
    }

    @Test
    fun videoLinkStartsAtTheTimestamp() {
        val url = "https://www.youtube.com/watch?v=AAAAAAAAAAA"
        assertEquals("$url&t=754s", videoLink(url, "12:34"))
        assertEquals("$url&t=3723s", videoLink(url, "1:02:03"))
        assertEquals(url, videoLink(url, null))
        assertEquals(url, videoLink(url, "around noon"))
        assertEquals(url, videoLink(url, "1:99"))
        assertNull(videoLink(null, "12:34"))
        assertNull(videoLink("https://evil.example/watch?v=x", "12:34"))
        val episode = withDetail.copy(videoUrl = url)
        assertEquals("$url&t=754s", mentionDetail(5, "AAA", listOf(episode), positions)?.videoLink)
    }

    @Test
    fun missingEpisodeOrTickerIsNotFound() {
        assertNull(mentionDetail(6, "AAA", listOf(withDetail), positions))
        assertNull(mentionDetail(5, "ZZZ", listOf(withDetail), positions))
    }
}
