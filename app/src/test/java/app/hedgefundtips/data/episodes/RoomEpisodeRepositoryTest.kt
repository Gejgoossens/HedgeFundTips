package app.hedgefundtips.data.episodes

import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.SyncResult
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** In-memory stand-in for the Room DAO, so sync logic runs as a plain JVM test. */
private class FakeEpisodeDao : EpisodeDao() {
    val episodes = MutableStateFlow<Map<Int, EpisodeWithDetails>>(emptyMap())

    override fun observeAll(): Flow<List<EpisodeWithDetails>> =
        episodes.map { m -> m.values.sortedByDescending { it.episode.number } }

    override fun observe(number: Int): Flow<EpisodeWithDetails?> = episodes.map { it[number] }

    override suspend fun shas() = episodes.value.values.map { EpisodeShaRow(it.episode.number, it.episode.sha) }

    override suspend fun insertEpisode(episode: EpisodeEntity) = error("use upsert")

    override suspend fun insertTickers(tickers: List<EpisodeTickerEntity>) = error("use upsert")

    override suspend fun insertSectors(sectors: List<EpisodeSectorEntity>) = error("use upsert")

    override suspend fun deleteTickers(number: Int) = error("use upsert")

    override suspend fun deleteSectors(number: Int) = error("use upsert")

    override suspend fun upsert(
        episode: EpisodeEntity,
        tickers: List<EpisodeTickerEntity>,
        sectors: List<EpisodeSectorEntity>,
    ) {
        episodes.value = episodes.value + (episode.number to EpisodeWithDetails(episode, tickers, sectors))
    }
}

class RoomEpisodeRepositoryTest {
    private val server = MockWebServer()
    private val files = mutableMapOf<String, MockResponse>()
    private val dao = FakeEpisodeDao()
    private lateinit var repository: RoomEpisodeRepository

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = files[request.path] ?: MockResponse().setResponseCode(404)
        }
        server.start()
        repository = RoomEpisodeRepository(dao, EpisodeRemote(OkHttpClient(), server.url("/")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun serve(path: String, body: String) {
        files[path] = MockResponse().setBody(body)
    }

    private fun serveDefault() {
        serve("/index.json", fixture("index.json"))
        serve("/episodes/101.json", fixture("101.json"))
        serve("/episodes/102.json", fixture("102.json"))
    }

    @Test
    fun firstSyncStoresAllAsNew() = runTest {
        serveDefault()
        assertEquals(SyncResult.Success(listOf(101, 102), emptyList()), repository.sync())

        val list = repository.observeEpisodes().first()
        assertEquals(listOf(102, 101), list.map { it.number })
        val ep101 = list[1]
        assertEquals(LocalDate.of(2026, 12, 4), ep101.date)
        assertEquals(listOf("Punt een.", "Punt twee.", "Punt drie."), ep101.summaryNl)
        assertEquals(listOf("DEMO", "TEST.AS"), ep101.tickers.map { it.ticker })
        assertEquals(Sentiment.NEGATIVE, ep101.tickers[1].sentiment)
        assertEquals("2027", ep101.sectors.single().horizon)
    }

    @Test
    fun mentionDetailIsStoredAndBlankOrMissingDetailIsNull() = runTest {
        serveDefault()
        repository.sync()
        val episode = requireNotNull(repository.observeEpisode(101).first())
        assertEquals("https://www.youtube.com/watch?v=AAAAAAAAAAA", episode.videoUrl)
        assertEquals(null, repository.observeEpisode(102).first()?.videoUrl)
        val tickers = episode.tickers
        assertEquals("Tom houdt het als waarde-idee.", tickers[0].detailNl)
        assertEquals("Still likes it.", tickers[0].quote)
        assertEquals("12:34", tickers[0].timestamp)
        assertEquals(listOf(null, null, null), tickers[1].let { listOf(it.detailNl, it.quote, it.timestamp) })
    }

    @Test
    fun unknownSentimentIsStoredWithFallback() = runTest {
        serveDefault()
        repository.sync()
        val ep102 = requireNotNull(repository.observeEpisode(102).first())
        assertEquals(Sentiment.UNKNOWN, ep102.tickers.single().sentiment)
    }

    @Test
    fun unchangedEpisodesAreNotDownloadedAgain() = runTest {
        serveDefault()
        repository.sync()
        val before = server.requestCount

        assertEquals(SyncResult.Success(emptyList(), emptyList()), repository.sync())
        assertEquals(before + 1, server.requestCount) // only index.json
    }

    @Test
    fun changedShaIsDownloadedAndReportedAsUpdated() = runTest {
        serveDefault()
        repository.sync()
        serve("/index.json", fixture("index.json").replace("bbb222", "ccc333"))
        val changed = fixture("102.json").replace("Voorbeeldaflevering met nieuwe velden", "Nieuwe titel")
        serve("/episodes/102.json", changed)

        assertEquals(SyncResult.Success(emptyList(), listOf(102)), repository.sync())
        assertEquals("Nieuwe titel", requireNotNull(repository.observeEpisode(102).first()).titleNl)
    }

    @Test
    fun indexErrorLeavesStoredDataIntact() = runTest {
        serveDefault()
        repository.sync()
        files.clear()

        assertTrue(repository.sync() is SyncResult.Failure)
        assertEquals(2, repository.observeEpisodes().first().size)
    }

    @Test
    fun brokenEpisodeFileIsSkippedAndRetriedLater() = runTest {
        serve("/index.json", fixture("index.json"))
        serve("/episodes/101.json", fixture("101.json"))
        serve("/episodes/102.json", "{ broken")

        assertEquals(SyncResult.Success(listOf(101), emptyList(), listOf(102)), repository.sync())

        serve("/episodes/102.json", fixture("102.json"))
        assertEquals(SyncResult.Success(listOf(102), emptyList()), repository.sync())
    }

    @Test
    fun duplicateIndexEntriesAreFetchedOnce() = runTest {
        serveDefault()
        serve(
            "/index.json",
            fixture(
                "index.json",
            ).replace("\"episodes\": [", "\"episodes\": [ { \"episode\": 101, \"sha\": \"aaa111\" },"),
        )
        assertEquals(SyncResult.Success(listOf(101, 102), emptyList()), repository.sync())
        assertEquals(3, server.requestCount)
    }
}
