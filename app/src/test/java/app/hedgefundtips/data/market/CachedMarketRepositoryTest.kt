package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.ChartPoint
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.FxQuote
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketDataException
import app.hedgefundtips.domain.market.MarketDataSource
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.Money
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now
}

private class FakeSource : MarketDataSource {
    var price = BigDecimal("10")
    var failing = false
    val failingSymbols = mutableSetOf<String>()
    val calls = mutableListOf<String>()

    private fun check(call: String) {
        calls += call
        if (failing) throw MarketDataException("offline")
    }

    override suspend fun search(query: String): List<Instrument> {
        check("search:$query")
        return emptyList()
    }

    override suspend fun quotes(symbols: List<String>): List<MarketQuote> {
        check("quotes:${symbols.joinToString()}")
        return symbols.filter { it !in failingSymbols }.map {
            MarketQuote(
                it,
                price,
                BigDecimal("9"),
                "USD",
                Instant.EPOCH,
            )
        }
    }

    override suspend fun chart(symbol: String, range: ChartRange): ChartSeries {
        check("chart:$symbol:$range")
        return ChartSeries(symbol, range, "USD", listOf(ChartPoint(Instant.ofEpochSecond(1), price)))
    }

    override suspend fun fxRate(from: String, to: String): FxQuote {
        check("fx:$from$to")
        if (from in failingSymbols) throw MarketDataException("no rate", rateLimited = from == "RLM")
        return FxQuote(from, to, BigDecimal("0.5"), Instant.EPOCH)
    }

    override suspend fun keyStats(symbol: String): KeyStats {
        check("stats:$symbol")
        return KeyStats(symbol, currency = "USD", peRatio = price, sector = "Technology")
    }

    override suspend fun news(symbol: String): List<NewsItem> {
        check("news:$symbol")
        return listOf(NewsItem("Demo news $price", "Demo Wire", Instant.ofEpochSecond(1), "https://example.com/n"))
    }
}

private class FakeCacheDao : MarketCacheDao {
    val quotes = mutableMapOf<String, QuoteCacheEntity>()
    val charts = mutableMapOf<Pair<String, String>, ChartCacheEntity>()
    val fx = mutableMapOf<String, FxCacheEntity>()
    val stats = mutableMapOf<String, KeyStatsCacheEntity>()
    val news = mutableMapOf<String, NewsCacheEntity>()

    override suspend fun quotes(symbols: List<String>) = symbols.mapNotNull { quotes[it] }

    override suspend fun upsertQuotes(quotes: List<QuoteCacheEntity>) = quotes.forEach { this.quotes[it.symbol] = it }

    override suspend fun chart(symbol: String, chartRange: String) = charts[symbol to chartRange]

    override suspend fun upsertChart(chart: ChartCacheEntity) {
        charts[chart.symbol to chart.chartRange] = chart
    }

    override suspend fun fx(currencies: List<String>) = currencies.mapNotNull { fx[it] }

    override suspend fun upsertFx(rates: List<FxCacheEntity>) = rates.forEach { fx[it.currency] = it }

    override suspend fun keyStats(symbol: String) = stats[symbol]

    override suspend fun upsertKeyStats(stats: KeyStatsCacheEntity) {
        this.stats[stats.symbol] = stats
    }

    override suspend fun news(symbol: String) = news[symbol]

    override suspend fun upsertNews(news: NewsCacheEntity) {
        this.news[news.symbol] = news
    }
}

class CachedMarketRepositoryTest {
    private val start = Instant.parse("2026-12-11T10:00:00Z")
    private val clock = MutableClock(start)
    private val source = FakeSource()
    private val dao = FakeCacheDao()
    private val repository = CachedMarketRepository(source, dao, clock, MarketCachePolicy())

    @Test
    fun freshQuotesComeFromCacheWithoutNetwork() = runTest {
        repository.quotes(listOf("AAA"))
        clock.now = start.plus(Duration.ofMinutes(4))
        source.price = BigDecimal("99")

        val result = repository.quotes(listOf("AAA"))
        assertEquals(BigDecimal("10"), result.value.getValue("AAA").price)
        assertEquals(start, result.fetchedAt)
        assertEquals(1, source.calls.size)
    }

    @Test
    fun staleQuotesAreRefreshed() = runTest {
        repository.quotes(listOf("AAA"))
        clock.now = start.plus(Duration.ofMinutes(6))
        source.price = BigDecimal("11")

        val result = repository.quotes(listOf("AAA"))
        assertEquals(BigDecimal("11"), result.value.getValue("AAA").price)
        assertEquals(clock.now, result.fetchedAt)
    }

    @Test
    fun onlyMissingSymbolsAreFetched() = runTest {
        repository.quotes(listOf("AAA"))
        repository.quotes(listOf("AAA", "BBB"))
        assertEquals(listOf("quotes:AAA", "quotes:BBB"), source.calls)
    }

    @Test
    fun offlineReturnsCacheWithItsTimeAndTheError() = runTest {
        repository.quotes(listOf("AAA"))
        clock.now = start.plus(Duration.ofHours(2))
        source.failing = true

        val result = repository.quotes(listOf("AAA"))
        assertEquals(BigDecimal("10"), result.value.getValue("AAA").price)
        assertEquals(start, result.fetchedAt)
        assertEquals("offline", result.error)
    }

    @Test
    fun offlineWithoutCacheIsEmptyNotACrash() = runTest {
        source.failing = true
        val result = repository.quotes(listOf("AAA"))
        assertEquals(emptyMap<String, MarketQuote>(), result.value)
        assertNull(result.fetchedAt)
    }

    @Test
    fun chartsLiveLongerThanQuotesExceptTheDayChart() = runTest {
        repository.chart("AAA", ChartRange.YEAR)
        repository.chart("AAA", ChartRange.DAY)
        clock.now = start.plus(Duration.ofHours(1))
        repository.chart("AAA", ChartRange.YEAR)
        repository.chart("AAA", ChartRange.DAY)
        assertEquals(listOf("chart:AAA:YEAR", "chart:AAA:DAY", "chart:AAA:DAY"), source.calls)
    }

    @Test
    fun chartSurvivesTheCacheRoundTrip() = runTest {
        repository.chart("AAA", ChartRange.MONTH)
        source.failing = true
        clock.now = start.plus(Duration.ofDays(1))
        val result = repository.chart("AAA", ChartRange.MONTH)
        assertEquals(listOf(BigDecimal("10")), result.value?.points?.map { it.close })
        assertEquals("offline", result.error)
    }

    @Test
    fun eurRatesSkipEurAndNormalisePence() = runTest {
        val rates = repository.eurRates(setOf("EUR", "USD", "GBp")).value
        assertEquals(listOf("fx:USDEUR", "fx:GBPEUR"), source.calls)
        assertEquals(BigDecimal("5.0"), rates.toEur(Money(BigDecimal("10"), "USD")))
        assertEquals(BigDecimal("10"), rates.toEur(Money(BigDecimal("10"), "EUR")))
    }

    @Test
    fun forceRefreshIgnoresTheCache() = runTest {
        repository.eurRates(setOf("USD"))
        repository.eurRates(setOf("USD"), forceRefresh = true)
        assertEquals(2, source.calls.size)
    }

    @Test
    fun blankSearchSendsNothing() = runTest {
        assertEquals(emptyList<Instrument>(), repository.search("  ").getOrThrow())
        assertEquals(emptyList<String>(), source.calls)
    }

    @Test
    fun partialFailureIsReportedAndKeepsTheOldQuote() = runTest {
        repository.quotes(listOf("AAA", "BBB"))
        clock.now = start.plus(Duration.ofMinutes(10))
        source.price = BigDecimal("12")
        source.failingSymbols += "BBB"

        val result = repository.quotes(listOf("AAA", "BBB"))
        assertEquals(BigDecimal("12"), result.value.getValue("AAA").price)
        assertEquals(BigDecimal("10"), result.value.getValue("BBB").price)
        assertEquals(start, result.fetchedAt)
        assertEquals("No fresh quote for BBB", result.error)
    }

    @Test
    fun corruptCacheRowIsAMissNotACrash() = runTest {
        dao.quotes["AAA"] = QuoteCacheEntity("AAA", "not a number", null, "USD", 0, start.toEpochMilli())
        dao.charts["AAA" to "MONTH"] = ChartCacheEntity("AAA", "MONTH", "USD", "{broken", start.toEpochMilli())
        dao.fx["USD"] = FxCacheEntity("USD", "x", start.toEpochMilli())

        assertEquals(BigDecimal("10"), repository.quotes(listOf("AAA")).value.getValue("AAA").price)
        assertEquals(1, repository.chart("AAA", ChartRange.MONTH).value?.points?.size)
        assertEquals(BigDecimal("5.0"), repository.eurRates(setOf("USD")).value.toEur(Money(BigDecimal("10"), "USD")))
    }

    @Test
    fun cacheFromTheFutureCountsAsStale() = runTest {
        clock.now = start.plus(Duration.ofDays(1))
        repository.quotes(listOf("AAA"))
        clock.now = start
        repository.quotes(listOf("AAA"))
        assertEquals(2, source.calls.size)
    }

    @Test
    fun missingFxRateIsUnknownNotOne() = runTest {
        source.failingSymbols += "CHF"
        val result = repository.eurRates(setOf("USD", "CHF"))
        assertNull(result.value.toEur(Money(BigDecimal("10"), "CHF")))
        assertEquals(BigDecimal("5.0"), result.value.toEur(Money(BigDecimal("10"), "USD")))
        assertEquals("No fresh FX rate for CHF", result.error)
    }

    @Test
    fun fxStopsAfterARateLimitAndReportsTheRest() = runTest {
        source.failingSymbols += "RLM"
        val result = repository.eurRates(linkedSetOf("RLM", "USD"))
        assertEquals(listOf("fx:RLMEUR"), source.calls)
        assertEquals("No fresh FX rate for RLM, USD", result.error)
    }

    @Test
    fun keyStatsLastADayAndSurviveTheCacheRoundTrip() = runTest {
        repository.keyStats("AAA")
        clock.now = start.plus(Duration.ofHours(23))
        val cached = repository.keyStats("AAA")
        assertEquals(listOf("stats:AAA"), source.calls)
        assertEquals(BigDecimal("10"), cached.value?.peRatio)
        assertEquals("Technology", cached.value?.sector)
        assertNull(cached.value?.dividendYield)
        source.failing = true
        clock.now = start.plus(Duration.ofHours(25))
        val offline = repository.keyStats("AAA")
        assertEquals(BigDecimal("10"), offline.value?.peRatio)
        assertEquals(start, offline.fetchedAt)
        assertEquals("offline", offline.error)
    }

    @Test
    fun newsLastsAnHour() = runTest {
        repository.news("AAA")
        clock.now = start.plus(Duration.ofMinutes(50))
        repository.news("AAA")
        clock.now = start.plus(Duration.ofMinutes(70))
        source.price = BigDecimal("11")
        val fresh = repository.news("AAA")
        assertEquals(listOf("news:AAA", "news:AAA"), source.calls)
        assertEquals(listOf("Demo news 11"), fresh.value.map { it.title })
        assertEquals("https://example.com/n", fresh.value.single().link)
    }

    @Test
    fun newsOfflineWithoutCacheIsEmpty() = runTest {
        source.failing = true
        val result = repository.news("AAA")
        assertEquals(emptyList<NewsItem>(), result.value)
        assertNull(result.fetchedAt)
        assertEquals("offline", result.error)
    }

    @Test
    fun corruptKeyStatsRowIsAMiss() = runTest {
        dao.stats["AAA"] = KeyStatsCacheEntity("AAA", "{\"peRatio\":\"not a number\"}", start.toEpochMilli())
        val result = repository.keyStats("AAA")
        assertEquals(listOf("stats:AAA"), source.calls)
        assertEquals(BigDecimal("10"), result.value?.peRatio)
    }
}
