package app.hedgefundtips.domain.episodes

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import org.junit.Assert.assertEquals
import org.junit.Test

class NewEpisodeNoticesTest {
    private val held = listOf(position(1, "AAA"), position(2, "BRK-B"))

    @Test
    fun firstRunNotifiesNothingAndMarksEverythingStored() {
        val decision = NewEpisodeNotices.decide(listOf(episode(101), episode(102)), null, held)
        assertEquals(emptyList<EpisodeNotice>(), decision.notices)
        assertEquals(102, decision.lastNotified)
    }

    @Test
    fun firstRunWithNothingStoredKeepsNoMark() {
        assertEquals(NoticeDecision(emptyList(), null), NewEpisodeNotices.decide(emptyList(), null, held))
    }

    @Test
    fun newEpisodeNotifiesWithHeldTickers() {
        val stored = listOf(
            episode(102, "AAA" to Sentiment.POSITIVE, "BRK.B" to Sentiment.NEUTRAL, "ZZZ" to Sentiment.NEGATIVE),
            episode(101),
        )
        val decision = NewEpisodeNotices.decide(stored, 101, held)
        assertEquals(listOf(EpisodeNotice(102, "Aflevering 102", listOf("AAA", "BRK-B"))), decision.notices)
        assertEquals(102, decision.lastNotified)
    }

    @Test
    fun nothingNewMeansNoNotification() {
        val decision = NewEpisodeNotices.decide(listOf(episode(102)), 102, held)
        assertEquals(emptyList<EpisodeNotice>(), decision.notices)
        assertEquals(102, decision.lastNotified)
    }

    @Test
    fun olderEpisodesFromABackfillNeverNotify() {
        val decision = NewEpisodeNotices.decide(listOf(episode(90), episode(102)), 102, held)
        assertEquals(emptyList<EpisodeNotice>(), decision.notices)
    }

    @Test
    fun manyNewEpisodesNotifyOnlyTheNewestFewOldestFirst() {
        val stored = (101..108).map { episode(it) }
        val decision = NewEpisodeNotices.decide(stored, 100, emptyList())
        assertEquals(listOf(106, 107, 108), decision.notices.map { it.number })
        assertEquals(108, decision.lastNotified)
    }
}
