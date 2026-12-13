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
import app.hedgefundtips.domain.insights.Headwind
import app.hedgefundtips.domain.insights.HeadwindNotice
import app.hedgefundtips.domain.insights.InsightsUseCase
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.settings.AlertSettings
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
    val headwinds = mutableListOf<HeadwindNotice>()

    override fun showNewEpisode(notice: EpisodeNotice) {
        shown += notice
    }

    override fun showHeadwind(notice: HeadwindNotice) {
        headwinds += notice
    }
}

private class FakeAlertSettings(var headwinds: Boolean = true) : AlertSettings {
    override fun observeHeadwindAlerts(): Flow<Boolean> = flowOf(headwinds)

    override suspend fun setHeadwindAlerts(enabled: Boolean) {
        headwinds = enabled
    }
}

/** Only CHIP has a sector (semiconductors); the TestData episodes are negative on semiconductors. */
private class SectorOnlyMarket : MarketRepository {
    override suspend fun keyStats(symbol: String): Cached<KeyStats?> = Cached(
        if (symbol == "CHIP") KeyStats(symbol, sector = "Technology", industry = "Semiconductors") else null,
        null,
    )

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> =
        error("unused")

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> = error("unused")

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> = error("unused")

    override suspend fun news(symbol: String): Cached<List<NewsItem>> = error("unused")

    override suspend fun search(query: String): Result<List<Instrument>> = error("unused")
}

class EpisodeSyncRunnerTest {
    private val episodes = FakeEpisodes()
    private val state = FakeState()
    private val notifier = RecordingNotifier()
    private val settings = FakeAlertSettings()
    private val positions = FakePositions(listOf(position(1, "AAA"), position(2, "CHIP")))
    private val runner = EpisodeSyncRunner(
        episodes,
        positions,
        state,
        notifier,
        InsightsUseCase(episodes, SectorOnlyMarket()),
        settings,
    )

    /** One handled episode (101), then a new one. */
    private suspend fun newEpisode(episode: Episode) {
        episodes.stored.value = listOf(episode(101))
        runner.run()
        episodes.stored.value = listOf(episode, episode(101))
        runner.run()
    }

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

    @Test
    fun negativeOnAHoldingOrItsSectorGivesOneHeadwindAlert() = runTest {
        newEpisode(episode(102, "AAA" to Sentiment.NEGATIVE, "OTHER" to Sentiment.NEGATIVE))
        runner.run()
        assertEquals(
            listOf(HeadwindNotice(102, "Aflevering 102", listOf(Headwind("AAA"), Headwind("CHIP", "semiconductors")))),
            notifier.headwinds,
        )
        assertEquals(listOf(102), notifier.shown.map { it.number }) // the normal notification too
    }

    @Test
    fun switchOffMeansNoHeadwindAlert() = runTest {
        settings.headwinds = false
        newEpisode(episode(102, "AAA" to Sentiment.NEGATIVE))
        assertEquals(emptyList<HeadwindNotice>(), notifier.headwinds)
        assertEquals(listOf(102), notifier.shown.map { it.number })
    }

    @Test
    fun backfilledEpisodesGiveNoHeadwindAlert() = runTest {
        episodes.stored.value = listOf(episode(101, "AAA" to Sentiment.NEGATIVE))
        runner.run()
        assertEquals(emptyList<HeadwindNotice>(), notifier.headwinds)
    }
}
