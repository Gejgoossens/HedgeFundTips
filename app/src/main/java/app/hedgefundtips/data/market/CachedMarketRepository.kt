package app.hedgefundtips.data.market

import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.MarketDataException
import app.hedgefundtips.domain.market.MarketDataSource
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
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
)

private const val QUOTE_MAX_AGE_MINUTES = 5L
private const val CHART_MAX_AGE_HOURS = 6L

class CachedMarketRepository @Inject constructor(
    private val source: MarketDataSource,
    private val dao: MarketCacheDao,
    private val clock: Clock,
    private val policy: MarketCachePolicy,
) : MarketRepository {

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> {
        val wanted = symbols.distinct()
        val now = clock.instant()
        val cached = dao.quotes(wanted).associateBy { it.symbol }.toMutableMap()
        val stale = wanted.filter { forceRefresh || isStale(cached[it]?.fetchedAt, policy.quoteMaxAge, now) }
        var error: String? = null
        if (stale.isNotEmpty()) {
            try {
                val fresh = source.quotes(stale).map { it.toEntity(now) }
                dao.upsertQuotes(fresh)
                fresh.forEach { cached[it.symbol] = it }
            } catch (e: MarketDataException) {
                error = e.message
            }
        }
        val shown = wanted.mapNotNull { cached[it] }
        return Cached(shown.associate { it.symbol to it.toDomain() }, oldestFetch(shown.map { it.fetchedAt }), error)
    }

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> {
        val now = clock.instant()
        val cached = dao.chart(symbol, range.name)
        val maxAge = if (range == ChartRange.DAY) policy.quoteMaxAge else policy.chartMaxAge
        if (!isStale(cached?.fetchedAt, maxAge, now)) return Cached(cached?.toDomain(), cached?.fetchedAt?.toInstant())
        return try {
            val fresh = source.chart(symbol, range).toEntity(now)
            dao.upsertChart(fresh)
            Cached(fresh.toDomain(), now)
        } catch (e: MarketDataException) {
            Cached(cached?.toDomain(), cached?.fetchedAt?.toInstant(), e.message)
        }
    }

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> {
        val wanted = currencies.map { Money(BigDecimal.ONE, it).normalized().currency }.filter { it != EUR }.distinct()
        val now = clock.instant()
        val cached = dao.fx(wanted).associateBy { it.currency }.toMutableMap()
        val stale = wanted.filter { forceRefresh || isStale(cached[it]?.fetchedAt, policy.fxMaxAge, now) }
        var error: String? = null
        val fresh = stale.mapNotNull { currency ->
            try {
                FxCacheEntity(currency, source.fxRate(currency, EUR).rate.toPlainString(), now.toEpochMilli())
            } catch (e: MarketDataException) {
                error = e.message
                null
            }
        }
        if (fresh.isNotEmpty()) dao.upsertFx(fresh)
        fresh.forEach { cached[it.currency] = it }
        val shown = wanted.mapNotNull { cached[it] }
        return Cached(
            FxRates(
                shown.associate {
                    it.currency to BigDecimal(it.eurPerUnit)
                },
            ),
            oldestFetch(shown.map { it.fetchedAt }),
            error,
        )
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
