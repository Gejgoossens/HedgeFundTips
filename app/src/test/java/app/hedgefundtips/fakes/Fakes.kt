package app.hedgefundtips.fakes

import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.SyncResult
import app.hedgefundtips.domain.market.Cached
import app.hedgefundtips.domain.market.ChartPoint
import app.hedgefundtips.domain.market.ChartRange
import app.hedgefundtips.domain.market.ChartSeries
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.MarketQuote
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.domain.portfolio.FxRates
import app.hedgefundtips.domain.portfolio.Position
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Shared fakes for ViewModel and use case tests. Everything is made up. */
class TestPositions(list: List<Position> = emptyList()) : PositionRepository {
    val flow = MutableStateFlow(list)
    val deleted = mutableListOf<Long>()

    override fun observePositions(): Flow<List<Position>> = flow

    override suspend fun add(position: Position): Long = error("unused")

    override suspend fun update(position: Position) = error("unused")

    override suspend fun delete(id: Long) {
        deleted += id
        flow.value = flow.value.filter { it.id != id }
    }

    override suspend fun replaceAll(positions: List<Position>) = error("unused")

    val merged = mutableListOf<Position>()

    override suspend fun merge(positions: List<Position>) {
        merged += positions
        // Like PositionDao.merge: same ticker and exchange overwrite (keeping the id), others are added.
        var list = flow.value
        positions.forEach { incoming ->
            val existing = list.firstOrNull { it.ticker == incoming.ticker && it.exchange == incoming.exchange }
            list = if (existing == null) {
                list + incoming
            } else {
                list.map { if (it == existing) incoming.copy(id = it.id) else it }
            }
        }
        flow.value = list
    }
}

class TestEpisodes(list: List<Episode> = emptyList()) : EpisodeRepository {
    val flow = MutableStateFlow(list)

    override fun observeEpisodes(): Flow<List<Episode>> = flow.map { l -> l.sortedByDescending { it.number } }

    override fun observeEpisode(number: Int): Flow<Episode?> = flow.map { l -> l.firstOrNull { it.number == number } }

    override suspend fun sync(): SyncResult = SyncResult.Success(emptyList(), emptyList())
}

/** Every quote is [price] in EUR (FX is empty, so EUR only); [error] marks every answer as stale. */
class TestMarket(
    var price: BigDecimal = BigDecimal("10"),
    var error: String? = null,
    val stats: Map<String, KeyStats> = emptyMap(),
    val newsBySymbol: Map<String, List<NewsItem>> = emptyMap(),
) : MarketRepository {
    val quoteCalls = mutableListOf<Pair<List<String>, Boolean>>()
    val chartCalls = mutableListOf<Pair<String, ChartRange>>()

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> {
        quoteCalls += symbols to forceRefresh
        return Cached(
            symbols.associateWith { MarketQuote(it, price, BigDecimal("9"), "EUR", Instant.EPOCH) },
            Instant.EPOCH,
            error,
        )
    }

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> {
        chartCalls += symbol to range
        val points =
            listOf(ChartPoint(Instant.ofEpochSecond(1), BigDecimal("9")), ChartPoint(Instant.ofEpochSecond(2), price))
        return Cached(ChartSeries(symbol, range, "EUR", points), Instant.EPOCH, error)
    }

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> =
        Cached(FxRates(emptyMap()), Instant.EPOCH)

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> = Cached(stats[symbol], Instant.EPOCH, error)

    override suspend fun news(symbol: String): Cached<List<NewsItem>> =
        Cached(newsBySymbol[symbol].orEmpty(), Instant.EPOCH, error)

    override suspend fun search(query: String): Result<List<Instrument>> = Result.success(emptyList())
}
