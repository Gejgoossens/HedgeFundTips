package app.hedgefundtips.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.market.ChartRange as MarketRange
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.portfolio.PortfolioHistory
import app.hedgefundtips.domain.portfolio.PortfolioMaths
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PricePoint
import app.hedgefundtips.domain.portfolio.Quote
import app.hedgefundtips.ui.components.ChartRange
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TodayViewModel @Inject constructor(
    positionRepository: PositionRepository,
    private val episodes: EpisodeRepository,
    private val market: MarketRepository,
    private val clock: Clock,
) : ViewModel() {
    private val range = MutableStateFlow(ChartRange.Month)
    private val snapshot = MutableStateFlow(MarketSnapshot())
    private val positions = positionRepository.observePositions()

    val state: StateFlow<TodayUiState> = combine(
        positions,
        episodes.observeEpisodes().map { it.firstOrNull() },
        snapshot,
        range,
    ) { positions, latest, snapshot, range ->
        todayState(LocalDateTime.now(clock), positions, latest, snapshot, range)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TodayUiState())

    init {
        // Until the background job (#5) exists, opening the app is when new episodes arrive.
        viewModelScope.launch { episodes.sync() }
        viewModelScope.launch {
            combine(
                positions.distinctUntilChanged(),
                range,
            ) { p, r -> p to r }.collectLatest { (p, r) -> refresh(p, r) }
        }
    }

    fun selectRange(newRange: ChartRange) {
        range.value = newRange
    }

    private suspend fun refresh(positions: List<Position>, range: ChartRange) {
        if (positions.isEmpty()) {
            snapshot.value = MarketSnapshot()
            return
        }
        // Only tickers go out (ADR 0004).
        val quotes = market.quotes(positions.map { it.ticker })
        val currencies = positions.map { it.currency }.toSet() + quotes.value.values.map { it.currency }
        val fx = market.eurRates(currencies)
        val portfolio = PortfolioMaths.portfolio(
            positions,
            quotes.value.mapValues { (_, q) -> Quote(q.price, q.previousClose, q.currency) },
            fx.value,
        )
        snapshot.value = MarketSnapshot(portfolio, quotes.fetchedAt, quotes.error ?: fx.error)
        val series = positions.map { it.ticker }.distinct().mapNotNull { ticker ->
            market.chart(ticker, range.toMarket()).value?.let { s ->
                ticker to (s.currency to s.points.map { PricePoint(it.time, it.close) })
            }
        }.toMap()
        val history = PortfolioHistory.values(positions, series, fx.value)
        snapshot.value = snapshot.value.copy(chart = history.map { it.second })
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

internal fun ChartRange.toMarket(): MarketRange = when (this) {
    ChartRange.Day -> MarketRange.DAY
    ChartRange.Week -> MarketRange.WEEK
    ChartRange.Month -> MarketRange.MONTH
    ChartRange.Year -> MarketRange.YEAR
    ChartRange.Max -> MarketRange.MAX
}
