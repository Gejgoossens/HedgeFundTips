package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.Sentiment.NEGATIVE
import app.hedgefundtips.domain.episodes.Sentiment.NEUTRAL
import app.hedgefundtips.domain.episodes.Sentiment.POSITIVE
import app.hedgefundtips.domain.episodes.Sentiment.UNKNOWN
import app.hedgefundtips.domain.episodes.TickerMention
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun episode(number: Int, vararg tickers: Pair<String, Sentiment>, sectors: List<SectorSignal> = emptyList()) =
    Episode(
        number = number,
        date = LocalDate.of(2026, 1, 1).plusDays(number.toLong()),
        url = "https://example.com/$number",
        titleNl = "Aflevering $number",
        summaryNl = listOf("a", "b", "c"),
        tickers = tickers.map { (t, s) -> TickerMention(t, s, "note $number") },
        sectors = sectors,
    )

class InsightsTest {
    @Test
    fun changedSentimentIsAChange() {
        val history = listOf(episode(10, "AAA" to POSITIVE))
        val change = Insights.viewChanges(episode(11, "AAA" to NEGATIVE), history).single()
        assertTrue(change.changed)
        assertFalse(change.isFirstMention)
        assertEquals(PreviousMention(10, LocalDate.of(2026, 1, 11), POSITIVE), change.previous)
    }

    @Test
    fun sameSentimentIsNoChange() {
        val change = Insights.viewChanges(episode(11, "AAA" to POSITIVE), listOf(episode(10, "AAA" to POSITIVE)))
            .single()
        assertFalse(change.changed)
        assertFalse(change.isFirstMention)
    }

    @Test
    fun firstMentionIsNewNotAChange() {
        val change = Insights.viewChanges(episode(11, "AAA" to NEGATIVE), listOf(episode(10, "BBB" to POSITIVE)))
            .single()
        assertTrue(change.isFirstMention)
        assertFalse(change.changed)
        assertNull(change.previous)
    }

    @Test
    fun gapsUseTheMostRecentEarlierMentionAndIgnoreLaterEpisodes() {
        val history = listOf(
            episode(3, "AAA" to NEGATIVE),
            episode(7, "AAA" to NEUTRAL),
            episode(8, "BBB" to POSITIVE),
            episode(20, "AAA" to POSITIVE),
        )
        val change = Insights.viewChanges(episode(12, "AAA" to POSITIVE), history.shuffled()).single()
        assertEquals(7, change.previous?.episodeNumber)
        assertEquals(NEUTRAL, change.previous?.sentiment)
        assertTrue(change.changed)
    }

    @Test
    fun severalMentionsInOneEpisodeUseTheFirst() {
        val history = listOf(episode(10, "BRK-B" to NEGATIVE, "BRK.B" to POSITIVE))
        val current = episode(11, "BRK.B" to POSITIVE, "AAA" to NEUTRAL, "brk-b" to NEGATIVE)
        val changes = Insights.viewChanges(current, history)
        assertEquals(listOf("BRK.B", "AAA"), changes.map { it.ticker })
        assertEquals(NEGATIVE, changes[0].previous?.sentiment)
        assertTrue(changes[0].changed)
    }

    @Test
    fun unknownSentimentIsNeverAChange() {
        val change = Insights.viewChanges(episode(11, "AAA" to UNKNOWN), listOf(episode(10, "AAA" to POSITIVE)))
            .single()
        assertFalse(change.changed)
    }

    @Test
    fun exchangeSuffixMatchesAcrossEpisodes() {
        val change = Insights.viewChanges(episode(11, "ASML" to NEGATIVE), listOf(episode(10, "ASML.AS" to POSITIVE)))
            .single()
        assertTrue(change.changed)
    }

    @Test
    fun sectorSignalTouchesHoldingsBySectorOrIndustry() {
        val chips = SectorSignal("Semis", NEGATIVE, "zwak", "2027")
        val banks = SectorSignal("banks", POSITIVE, "sterk")
        val energy = SectorSignal("energy", NEUTRAL, "afwachten")
        val holdings = listOf(
            HoldingSector("DEMO.AS", "Technology", "Semiconductor Equipment & Materials"),
            HoldingSector("CHIP", "Technology", "Semiconductors"),
            HoldingSector("BANK", "Financial Services", "Banks - Regional"),
            HoldingSector("DEMW.DE", null, null),
        )
        val touches = Insights.sectorSignals(episode(5, sectors = listOf(chips, banks, energy)), holdings)
        assertEquals(listOf(chips, banks), touches.map { it.signal })
        assertEquals(listOf("DEMO.AS", "CHIP"), touches[0].tickers)
        assertEquals(listOf("BANK"), touches[1].tickers)
    }

    @Test
    fun mentionsOfATickerAreNewestFirstWithTheirChanges() {
        val history = listOf(
            episode(1, "AAA" to POSITIVE),
            episode(2, "BBB" to POSITIVE),
            episode(3, "AAA.AS" to NEGATIVE),
        )
        val mentions = Insights.mentionsOf("aaa", history)
        assertEquals(listOf(3, 1), mentions.map { it.episodeNumber })
        assertTrue(mentions[0].change.changed)
        assertTrue(mentions[1].change.isFirstMention)
    }
}
