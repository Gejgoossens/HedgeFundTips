package app.hedgefundtips.data.system

import app.hedgefundtips.TestData.episode
import app.hedgefundtips.TestData.position
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeNotice
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.NotificationState
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.SyncResult
import app.hedgefundtips.domain.portfolio.Position
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeEpisodes(var onSync: () -> SyncResult = { SyncResult.Success(emptyList(), emptyList()) }) :
    EpisodeRepository {
    val stored = MutableStateFlow<List<Episode>>(emptyList())

    override fun observeEpisodes(): Flow<List<Episode>> = stored

    override fun observeEpisode(number: Int): Flow<Episode?> = flowOf(stored.value.firstOrNull { it.number == number })

    override suspend fun sync(): SyncResult = onSync()
}

private class FakePositions(private val list: List<Position>) : PositionRepository {
    override fun observePositions(): Flow<List<Position>> = flowOf(list)

    override suspend fun add(position: Position): Long = error("unused")

    override suspend fun update(position: Position) = error("unused")

    override suspend fun delete(id: Long) = error("unused")

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    override suspend fun merge(positions: List<Position>) = error("unused")
}

private class FakeState(var last: Int? = null) : NotificationState {
    override suspend fun lastNotifiedEpisode(): Int? = last

    override suspend fun setLastNotifiedEpisode(number: Int) {
        last = number
    }
}

private class RecordingNotifier : EpisodeNotifier {
    val shown = mutableListOf<EpisodeNotice>()

    override fun showNewEpisode(notice: EpisodeNotice) {
        shown += notice
    }
}

class EpisodeSyncRunnerTest {
    private val episodes = FakeEpisodes()
    private val state = FakeState()
    private val notifier = RecordingNotifier()
    private val runner = EpisodeSyncRunner(episodes, FakePositions(listOf(position(1, "AAA"))), state, notifier)

    @Test
    fun firstSyncAfterInstallDoesNotNotify() = runTest {
        episodes.onSync = {
            episodes.stored.value = listOf(episode(101), episode(102))
            SyncResult.Success(listOf(101, 102), emptyList())
        }
        assertTrue(runner.run())
        assertEquals(emptyList<EpisodeNotice>(), notifier.shown)
        assertEquals(102, state.last)
    }

    @Test
    fun aNewEpisodeNotifiesOnceAcrossReruns() = runTest {
        episodes.stored.value = listOf(episode(101))
        runner.run()
        episodes.onSync = {
            episodes.stored.value = listOf(episode(102, "AAA" to Sentiment.POSITIVE), episode(101))
            SyncResult.Success(listOf(102), emptyList())
        }
        runner.run()
        runner.run()
        assertEquals(listOf(EpisodeNotice(102, "Aflevering 102", listOf("AAA"))), notifier.shown)
    }

    @Test
    fun anEpisodeStoredByOpeningTheAppStillNotifiesFromTheJob() = runTest {
        episodes.stored.value = listOf(episode(101))
        runner.run()
        episodes.stored.value = listOf(episode(102), episode(101)) // the Today screen synced it
        runner.run()
        assertEquals(listOf(102), notifier.shown.map { it.number })
    }

    @Test
    fun failedSyncAsksForARetryButStillHandlesWhatIsStored() = runTest {
        state.last = 101
        episodes.stored.value = listOf(episode(102), episode(101))
        episodes.onSync = { SyncResult.Failure("offline") }
        assertFalse(runner.run())
        assertEquals(listOf(102), notifier.shown.map { it.number })
    }
}
