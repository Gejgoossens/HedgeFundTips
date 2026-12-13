package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.InstrumentType
import app.hedgefundtips.domain.market.MarketDataException
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun yahoo(name: String): String =
    requireNotNull(YahooMarketDataSourceTest::class.java.classLoader?.getResource("yahoo/$name")) { name }.readText()

class YahooMarketDataSourceTest {
    private val server = MockWebServer()
    private lateinit var source: YahooMarketDataSource

    @Before
    fun setUp() {
        server.start()
        source = YahooMarketDataSource(OkHttpClient(), server.url("/"))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun respond(body: String, code: Int = 200) = server.enqueue(
        MockResponse().setResponseCode(code).setBody(body),
    )

    @Test
    fun searchMapsTypesAndSkipsEntriesWithoutSymbol() = runTest {
        respond(yahoo("search.json"))
        val results = source.search("demo")
        assertEquals(listOf("DEMO.AS", "DEMW.DE"), results.map { it.symbol })
        assertEquals(InstrumentType.STOCK, results[0].type)
        assertEquals("Demo Holding N.V.", results[0].name)
        assertEquals("Amsterdam", results[0].exchange)
        assertEquals(InstrumentType.ETF, results[1].type)
        val request = server.takeRequest()
        assertEquals("/v1/finance/search", request.requestUrl?.encodedPath)
        assertEquals("demo", request.requestUrl?.queryParameter("q"))
        assertTrue(request.getHeader("User-Agent").orEmpty().startsWith("Mozilla/5.0"))
    }

    @Test
    fun quoteReadsExactPriceAndPreviousClose() = runTest {
        respond(yahoo("chart-quote.json"))
        val quote = source.quotes(listOf("DEMO.AS")).single()
        assertEquals(BigDecimal("652.4000244140625"), quote.price)
        assertEquals(BigDecimal("640.1"), quote.previousClose)
        assertEquals("EUR", quote.currency)
        assertEquals(Instant.ofEpochSecond(1765465200), quote.time)
        assertEquals("/v8/finance/chart/DEMO.AS", server.takeRequest().requestUrl?.encodedPath)
    }

    @Test
    fun quotesSkipsFailedSymbolsWhenOthersWork() = runTest {
        respond(yahoo("chart-not-found.json"), code = 404)
        respond(yahoo("chart-quote.json"))
        assertEquals(listOf("DEMO.AS"), source.quotes(listOf("GONE", "DEMO.AS")).map { it.symbol })
    }

    @Test(expected = MarketDataException::class)
    fun quotesThrowsWhenAllFail() = runTest {
        respond(yahoo("chart-not-found.json"))
        source.quotes(listOf("GONE"))
    }

    @Test
    fun chartDropsNullClosesAndUsesRangeParameters() = runTest {
        respond(yahoo("chart-month.json"))
        val series = source.chart("DEMO", ChartRange.MONTH)
        assertEquals(listOf(BigDecimal("11.5"), BigDecimal("12.5")), series.points.map { it.close })
        assertEquals("USD", series.currency)
        val url = server.takeRequest().requestUrl
        assertEquals("1mo", url?.queryParameter("range"))
        assertEquals("1d", url?.queryParameter("interval"))
    }

    @Test
    fun fxRateUsesYahooPairSymbol() = runTest {
        respond(yahoo("chart-fx.json"))
        val fx = source.fxRate("USD", "EUR")
        assertEquals(BigDecimal("0.92"), fx.rate)
        assertEquals("/v8/finance/chart/USDEUR=X", server.takeRequest().requestUrl?.encodedPath)
    }

    @Test(expected = MarketDataException::class)
    fun rateLimitIsATypedError() = runTest {
        respond("Too Many Requests", code = 429)
        source.search("demo")
    }

    @Test(expected = MarketDataException::class)
    fun changedJsonIsATypedError() = runTest {
        respond("""{"chart": "something else"}""")
        source.chart("DEMO", ChartRange.DAY)
    }

    @Test
    fun quotesStopAfterARateLimit() = runTest {
        respond(yahoo("chart-quote.json"))
        respond("Too Many Requests", code = 429)
        respond(yahoo("chart-quote.json"))
        assertEquals(listOf("DEMO.AS"), source.quotes(listOf("DEMO.AS", "B", "C")).map { it.symbol })
        assertEquals(2, server.requestCount)
    }
}
