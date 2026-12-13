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
import org.junit.Assert.assertNull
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
        val client = OkHttpClient()
        val session = YahooSession(client, server.url("/fc/"), server.url("/"))
        source = YahooMarketDataSource(client, server.url("/"), session)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun respond(body: String, code: Int = 200) = server.enqueue(
        MockResponse().setResponseCode(code).setBody(body),
    )

    /** What fc.yahoo.com and getcrumb answer: a cookie on a 404, then the crumb. */
    private fun respondSession(crumb: String = "demoCrumb", cookie: String = "A3=demo") {
        server.enqueue(
            MockResponse().setResponseCode(404).addHeader("Set-Cookie", "$cookie; Domain=.yahoo.com; Secure"),
        )
        respond(crumb)
    }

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

    @Test
    fun keyStatsForAStockUseTheCookieAndCrumb() = runTest {
        respondSession()
        respond(yahoo("summary-stock.json"))
        val stats = source.keyStats("DEMO")
        assertEquals(0, BigDecimal("123456789012").compareTo(stats.marketCap))
        assertEquals(BigDecimal("24.51"), stats.peRatio)
        assertEquals(BigDecimal("0.0123"), stats.dividendYield)
        assertEquals(BigDecimal("81.5"), stats.low52)
        assertEquals(BigDecimal("142.25"), stats.high52)
        assertEquals(Instant.ofEpochSecond(1770076800), stats.nextEarnings)
        assertEquals("Technology", stats.sector)
        assertEquals("Semiconductors", stats.industry)
        assertEquals("USD", stats.currency)
        assertEquals("/fc/", server.takeRequest().requestUrl?.encodedPath)
        val crumbRequest = server.takeRequest()
        assertEquals("/v1/test/getcrumb", crumbRequest.requestUrl?.encodedPath)
        assertEquals("A3=demo", crumbRequest.getHeader("Cookie"))
        val summary = server.takeRequest()
        assertEquals("/v10/finance/quoteSummary/DEMO", summary.requestUrl?.encodedPath)
        assertEquals("demoCrumb", summary.requestUrl?.queryParameter("crumb"))
        assertEquals("A3=demo", summary.getHeader("Cookie"))
    }

    @Test
    fun keyStatsForAnEtfLeaveMissingFieldsEmpty() = runTest {
        respondSession()
        respond(yahoo("summary-etf.json"))
        val stats = source.keyStats("DEMW.DE")
        assertNull(stats.marketCap)
        assertNull(stats.peRatio)
        assertNull(stats.sector)
        assertNull(stats.industry)
        assertNull(stats.nextEarnings)
        assertEquals(BigDecimal("0.0185"), stats.dividendYield)
        assertEquals("EUR", stats.currency)
    }

    @Test
    fun keyStatsForAEuropeanTicker() = runTest {
        respondSession()
        respond(yahoo("summary-eu.json"))
        val stats = source.keyStats("DEMO.AS")
        assertEquals(0, BigDecimal("250000000000").compareTo(stats.marketCap))
        assertEquals(0, BigDecimal("780").compareTo(stats.high52))
        assertEquals("Semiconductor Equipment & Materials", stats.industry)
        assertNull(stats.nextEarnings)
    }

    @Test
    fun sessionIsReusedAndRenewedOnceWhenRefused() = runTest {
        respondSession()
        respond(yahoo("summary-stock.json"))
        source.keyStats("DEMO")
        respond("{\"finance\":{\"error\":{\"code\":\"Unauthorized\"}}}", code = 401)
        respondSession(crumb = "newCrumb", cookie = "A3=new")
        respond(yahoo("summary-eu.json"))
        assertEquals("Semiconductor Equipment & Materials", source.keyStats("DEMO.AS").industry)
        repeat(3) { server.takeRequest() }
        assertEquals("demoCrumb", server.takeRequest().requestUrl?.queryParameter("crumb"))
        repeat(2) { server.takeRequest() }
        val retry = server.takeRequest()
        assertEquals("newCrumb", retry.requestUrl?.queryParameter("crumb"))
        assertEquals("A3=new", retry.getHeader("Cookie"))
    }

    @Test(expected = MarketDataException::class)
    fun keyStatsForAnUnknownSymbolFail() = runTest {
        respondSession()
        respond(yahoo("summary-not-found.json"), code = 404)
        source.keyStats("GONE")
    }

    @Test(expected = MarketDataException::class)
    fun noCrumbIsAMarketDataError() = runTest {
        respondSession(crumb = "<html>consent</html>")
        source.keyStats("DEMO")
    }

    @Test
    fun newsKeepsHttpsStoriesNewestFirst() = runTest {
        respond(yahoo("news.json"))
        val news = source.news("DEMO")
        assertEquals(listOf("Newer story about Demo", "Demo Holding beats estimates"), news.map { it.title })
        assertEquals("Example Times", news[0].publisher)
        assertEquals(Instant.ofEpochSecond(1765450000), news[0].time)
        assertEquals("https://finance.example.com/news/a2", news[0].link)
        val request = server.takeRequest()
        assertEquals("/v1/finance/search", request.requestUrl?.encodedPath)
        assertEquals("DEMO", request.requestUrl?.queryParameter("q"))
        assertEquals("0", request.requestUrl?.queryParameter("quotesCount"))
        assertNull(request.getHeader("Cookie"))
    }
}
