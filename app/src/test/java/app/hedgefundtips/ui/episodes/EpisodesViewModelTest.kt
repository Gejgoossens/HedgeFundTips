package app.hedgefundtips.ui.episodes

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.SyncResult
import app.hedgefundtips.domain.portfolio.Position
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class NoPositions : PositionRepository {
    override fun observePositions(): Flow<List<Position>> = flowOf(emptyList())

    override suspend fun add(position: Position): Long = error("unused")

    override suspend fun update(position: Position) = error("unused")

    override suspend fun delete(id: Long) = error("unused")

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    override suspend fun merge(positions: List<Position>) = error("unused")
}

/** A sync that waits until the test lets it finish. */
private class SlowSync : EpisodeRepository {
    var syncs = 0
    val done = CompletableDeferred<Unit>()

    override fun observeEpisodes(): Flow<List<Episode>> = flowOf(emptyList())

    override fun observeEpisode(number: Int): Flow<Episode?> = flowOf(null)

    override suspend fun sync(): SyncResult {
        syncs++
        done.await()
        return SyncResult.Success(emptyList(), listOf(374), emptyList())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EpisodesViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `pull to refresh syncs once and shows the spinner until the sync is done`() = runTest {
        val episodes = SlowSync()
        val viewModel = EpisodesViewModel(episodes, NoPositions())

        viewModel.refresh()
        viewModel.refresh() // a second pull while syncing does not start another sync
        assertTrue(viewModel.refreshing.value)
        assertEquals(1, episodes.syncs)

        episodes.done.complete(Unit)
        assertFalse(viewModel.refreshing.value)
    }
}
