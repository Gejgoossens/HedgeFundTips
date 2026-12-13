package app.hedgefundtips.domain.insights

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.market.SymbolMatcher
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionType
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class EpisodeInsights(val viewChanges: List<ViewChange>, val sectorSignals: List<SectorTouch>)

/** [sectorSignals]: from the most recent episodes, newest first, those that touch this holding. */
data class StockInsights(val mentions: List<MentionInEpisode>, val sectorSignals: List<EpisodeSectorTouch>)

data class EpisodeSectorTouch(val episode: Episode, val touch: SectorTouch)

/**
 * What the episode and stock screens call. Sectors come from cached key stats (#8); only stocks are looked up,
 * since ETFs have no sector. Only tickers reach the market repository, never quantities or values.
 */
class InsightsUseCase @Inject constructor(
    private val episodes: EpisodeRepository,
    private val market: MarketRepository,
) {
    suspend fun forEpisode(episode: Episode, positions: List<Position>): EpisodeInsights {
        val history = episodes.observeEpisodes().first()
        val sectors = if (episode.sectors.isEmpty()) emptyList() else holdingSectors(positions)
        return EpisodeInsights(Insights.viewChanges(episode, history), Insights.sectorSignals(episode, sectors))
    }

    suspend fun forStock(position: Position): StockInsights {
        val history = episodes.observeEpisodes().first()
        val sector = holdingSectors(listOf(position))
        val touches = history.sortedByDescending { it.number }.take(RECENT_EPISODES).flatMap { episode ->
            Insights.sectorSignals(episode, sector).map { EpisodeSectorTouch(episode, it) }
        }
        return StockInsights(Insights.mentionsOf(position.ticker, history), touches)
    }

    /** For a ticker that is not held: every episode that mentions it, no sector signals (those need a holding). */
    suspend fun forTicker(ticker: String): StockInsights =
        StockInsights(Insights.mentionsOf(ticker, episodes.observeEpisodes().first()), emptyList())

    /** Headwinds for a new episode; sectors are only looked up when the episode is negative on a sector. */
    suspend fun headwinds(episode: Episode, positions: List<Position>): List<Headwind> {
        val sectors = if (Headwinds.hasNegativeSector(episode)) holdingSectors(positions) else emptyList()
        return Headwinds.find(episode, positions, sectors)
    }

    private suspend fun holdingSectors(positions: List<Position>): List<HoldingSector> =
        positions.filter { it.type == PositionType.STOCK }
            .distinctBy { SymbolMatcher.key(it.ticker) }
            .map { position ->
                val stats = market.keyStats(position.ticker).value
                HoldingSector(position.ticker, stats?.sector, stats?.industry)
            }

    private companion object {
        /** How far back the stock screen looks for sector signals. */
        const val RECENT_EPISODES = 10
    }
}
