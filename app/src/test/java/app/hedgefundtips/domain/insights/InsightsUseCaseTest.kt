package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment.NEGATIVE
import app.hedgefundtips.domain.episodes.Sentiment.POSITIVE
import app.hedgefundtips.domain.episodes.SyncResult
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
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class StoredEpisodes(private val list: List<Episode>) : EpisodeRepository {
    override fun observeEpisodes(): Flow<List<Episode>> = flowOf(list)

    override fun observeEpisode(number: Int): Flow<Episode?> = flowOf(list.firstOrNull { it.number == number })

    override suspend fun sync(): SyncResult = error("unused")
}

/** Sectors per ticker; records which tickers were asked for. */
private class SectorMarket(private val sectors: Map<String, Pair<String, String>>) : MarketRepository {
    val asked = mutableListOf<String>()

    override suspend fun keyStats(symbol: String): Cached<KeyStats?> {
        asked += symbol
        val (sector, industry) = sectors[symbol] ?: return Cached(null, null, "offline")
        return Cached(KeyStats(symbol, sector = sector, industry = industry), null)
    }

    override suspend fun quotes(symbols: List<String>, forceRefresh: Boolean): Cached<Map<String, MarketQuote>> =
        error("unused")

    override suspend fun chart(symbol: String, range: ChartRange): Cached<ChartSeries?> = error("unused")

    override suspend fun eurRates(currencies: Set<String>, forceRefresh: Boolean): Cached<FxRates> = error("unused")

    override suspend fun news(symbol: String): Cached<List<NewsItem>> = error("unused")

    override suspend fun search(query: String): Result<List<Instrument>> = error("unused")
}

// Made-up positions; nothing here is the owner's portfolio.
private fun position(ticker: String, type: PositionType = PositionType.STOCK) = Position(
    ticker = ticker,
    exchange = "DEMO",
    name = "Demo $ticker",
    type = type,
    quantity = BigDecimal.ONE,
    averageBuyPrice = BigDecimal.TEN,
    currency = "EUR",
)

class InsightsUseCaseTest {
    private val chips = SectorSignal("semiconductors", NEGATIVE, "zwak")
    private val history = listOf(
        episode(1, "CHIP" to POSITIVE),
        episode(2, "CHIP" to NEGATIVE, sectors = listOf(chips)),
    )
    private val market = SectorMarket(mapOf("CHIP" to ("Technology" to "Semiconductors")))
    private val useCase = InsightsUseCase(StoredEpisodes(history), market)

    @Test
    fun episodeInsightsCombineViewChangesAndSectorSignals() = runTest {
        val insights = useCase.forEpisode(history[1], listOf(position("CHIP"), position("DEMW.DE", PositionType.ETF)))
        assertTrue(insights.viewChanges.single().changed)
        assertEquals(listOf("CHIP"), insights.sectorSignals.single().tickers)
        assertEquals(listOf("CHIP"), market.asked) // ETFs have no sector: not looked up
    }

    @Test
    fun episodeWithoutSectorsLooksNothingUp() = runTest {
        useCase.forEpisode(history[0], listOf(position("CHIP")))
        assertEquals(emptyList<String>(), market.asked)
    }

    @Test
    fun stockInsightsListMentionsAndRecentSectorSignals() = runTest {
        val insights = useCase.forStock(position("CHIP"))
        assertEquals(listOf(2, 1), insights.mentions.map { it.episodeNumber })
        assertEquals(2, insights.sectorSignals.single().episode.number)
    }

    @Test
    fun aTickerThatIsNotHeldStillGetsItsMentions() = runTest {
        val insights = useCase.forTicker("CHIP")
        assertEquals(listOf(2, 1), insights.mentions.map { it.episodeNumber })
        assertEquals(emptyList<EpisodeSectorTouch>(), insights.sectorSignals)
        assertEquals(emptyList<String>(), market.asked)
    }

    @Test
    fun unknownSectorTouchesNothing() = runTest {
        val insights = useCase.forStock(position("OTHER"))
        assertEquals(emptyList<EpisodeSectorTouch>(), insights.sectorSignals)
    }
}
