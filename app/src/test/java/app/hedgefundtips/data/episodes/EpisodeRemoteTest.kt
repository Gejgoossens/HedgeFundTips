package app.hedgefundtips.data.episodes

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

internal fun fixture(name: String): String =
    requireNotNull(EpisodeRemoteTest::class.java.classLoader?.getResource("episodes/$name")) { name }.readText()

class EpisodeRemoteTest {
    private val server = MockWebServer()
    private lateinit var remote: EpisodeRemote

    @Before
    fun setUp() {
        server.start()
        remote = EpisodeRemote(OkHttpClient(), server.url("/data/"))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun readsIndexFromBaseUrl() = runTest {
        server.enqueue(MockResponse().setBody(fixture("index.json")))
        val index = remote.index()
        assertEquals(listOf(101 to "aaa111", 102 to "bbb222"), index.episodes.map { it.episode to it.sha })
        assertEquals("/data/index.json", server.takeRequest().path)
    }

    @Test
    fun readsEpisodeAndSendsNoToken() = runTest {
        server.enqueue(MockResponse().setBody(fixture("101.json")))
        val episode = remote.episode(101)
        assertEquals("Voorbeeldaflevering over chips", episode.titleNl)
        assertEquals(2, episode.tickers.size)
        assertNull(episode.tickers[1].theme)
        val request = server.takeRequest()
        assertEquals("/data/episodes/101.json", request.path)
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun ignoresUnknownFieldsAndKeepsUnknownSentimentAsText() = runTest {
        server.enqueue(MockResponse().setBody(fixture("102.json")))
        val episode = remote.episode(102)
        assertEquals("very-bullish", episode.tickers.single().sentiment)
    }

    @Test(expected = EpisodeRemoteException::class)
    fun httpErrorThrows() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        remote.episode(999)
    }

    @Test(expected = EpisodeRemoteException::class)
    fun brokenJsonThrows() = runTest {
        server.enqueue(MockResponse().setBody("{ not json"))
        remote.index()
    }
}
