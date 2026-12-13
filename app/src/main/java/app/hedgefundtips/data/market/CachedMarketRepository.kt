package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketDataException
import app.hedgefundtips.domain.market.MarketDataSource
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Money
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

/** How old cached data may be before it is fetched again. */
data class MarketCachePolicy(
    val quoteMaxAge: Duration = Duration.ofMinutes(QUOTE_MAX_AGE_MINUTES),
    val chartMaxAge: Duration = Duration.ofHours(CHART_MAX_AGE_HOURS),
    val fxMaxAge: Duration = Duration.ofHours(1),
    val keyStatsMaxAge: Duration = Duration.ofHours(KEY_STATS_MAX_AGE_HOURS),
    val newsMaxAge: Duration = Duration.ofHours(1),
)

private const val QUOTE_MAX_AGE_MINUTES = 5L
private const val CHART_MAX_AGE_HOURS = 6L
private const val KEY_STATS_MAX_AGE_HOURS = 24L

class CachedMarketRepository @Inject constructor(
    private val source: MarketDataSource,
    private val dao: MarketCacheDao,
    private val clock: Clock,
    private val policy: MarketCachePolicy,
) : MarketRepository {

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> {
        val wanted = symbols.distinct()
        val now = clock.instant()
        // A row that can't be read back counts as a cache miss, never as a crash.
        val cached = dao.quotes(wanted).mapNotNull { row -> row.decoded()?.let { row.symbol to (it to row.fetchedAt) } }
            .toMap().toMutableMap()
        val stale = wanted.filter { forceRefresh || isStale(cached[it]?.second, policy.quoteMaxAge, now) }
        var error: String? = null
        if (stale.isNotEmpty()) {
            try {
                val fresh = source.quotes(stale)
                dao.upsertQuotes(fresh.map { it.toEntity(now) })
                fresh.forEach { cached[it.symbol] = it to now.toEpochMilli() }
                val missing = stale - fresh.map { it.symbol }.toSet()
                if (missing.isNotEmpty()) error = "No fresh quote for ${missing.joinToString()}"
            } catch (e: MarketDataException) {
                error = e.message
            }
        }
        val shown = wanted.mapNotNull { symbol -> cached[symbol]?.let { symbol to it } }
        return Cached(
            shown.associate { (symbol, v) -> symbol to v.first },
            oldestFetch(shown.map { it.second.second }),
            error,
        )
    }

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> {
        val now = clock.instant()
        val row = dao.chart(symbol, range.name)
        val cached = row?.decoded()
        val cachedAt = row?.fetchedAt?.takeIf { cached != null }
        val maxAge = if (range == ChartRange.DAY) policy.quoteMaxAge else policy.chartMaxAge
        if (!isStale(cachedAt, maxAge, now)) return Cached(cached, cachedAt?.toInstant())
        return try {
            val fresh = source.chart(symbol, range)
            dao.upsertChart(fresh.toEntity(now))
            Cached(fresh, now)
        } catch (e: MarketDataException) {
            Cached(cached, cachedAt?.toInstant(), e.message)
        }
    }

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> {
        val wanted = currencies.map { Money(BigDecimal.ONE, it).normalized().currency }.filter { it != EUR }.distinct()
        val now = clock.instant()
        val cached = dao.fx(wanted).mapNotNull { row -> row.decoded()?.let { row.currency to (it to row.fetchedAt) } }
            .toMap().toMutableMap()
        val stale = wanted.filter { forceRefresh || isStale(cached[it]?.second, policy.fxMaxAge, now) }
        val failed = mutableListOf<String>()
        val fresh = mutableListOf<Pair<String, BigDecimal>>()
        for (currency in stale) {
            try {
                fresh += currency to source.fxRate(currency, EUR).rate
            } catch (e: MarketDataException) {
                failed += currency
                if (e.rateLimited) break // keep cached rates for the rest
            }
        }
        failed += stale.drop(fresh.size + failed.size)
        if (fresh.isNotEmpty()) {
            dao.upsertFx(fresh.map { (c, rate) -> FxCacheEntity(c, rate.toPlainString(), now.toEpochMilli()) })
        }
        fresh.forEach { (c, rate) -> cached[c] = rate to now.toEpochMilli() }
        val shown = wanted.mapNotNull { c -> cached[c]?.let { c to it } }
        // A currency without any rate is simply absent: FxRates.toEur gives null and the position shows "no price".
        val error = if (failed.isEmpty()) null else "No fresh FX rate for ${failed.joinToString()}"
        val rates = FxRates(shown.associate { (c, v) -> c to v.first })
        return Cached(rates, oldestFetch(shown.map { it.second.second }), error)
    }

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> {
        val row = dao.keyStats(symbol)
        return cachedOne(row?.decoded(), row?.fetchedAt, policy.keyStatsMaxAge) {
            source.keyStats(symbol).also { dao.upsertKeyStats(it.toEntity(clock.instant())) }
        }
    }

    override suspend fun news(symbol: String): Cached<List<NewsItem>> {
        val row = dao.news(symbol)
        val cached = cachedOne(row?.decoded(), row?.fetchedAt, policy.newsMaxAge) {
            source.news(symbol).also { dao.upsertNews(newsEntity(symbol, it, clock.instant())) }
        }
        return Cached(cached.value.orEmpty(), cached.fetchedAt, cached.error)
    }

    /** One cached value: the cache while it is fresh, else [fetch], else the cache with the error. */
    private suspend fun <T : Any> cachedOne(
        cached: T?,
        fetchedAt: Long?,
        maxAge: Duration,
        fetch: suspend () -> T,
    ): Cached<T?> {
        val now = clock.instant()
        val cachedAt = fetchedAt?.takeIf { cached != null }
        if (!isStale(cachedAt, maxAge, now)) return Cached(cached, cachedAt?.toInstant())
        return try {
            Cached(fetch(), now)
        } catch (e: MarketDataException) {
            Cached(cached, cachedAt?.toInstant(), e.message)
        }
    }

    override suspend fun search(query: String): Result<List<Instrument>> = try {
        Result.success(if (query.isBlank()) emptyList() else source.search(query.trim()))
    } catch (e: MarketDataException) {
        Result.failure(e)
    }

    private companion object {
        const val EUR = "EUR"
    }
}
