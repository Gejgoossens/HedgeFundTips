package app.hedgefundtips.ui.portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.today.MarketSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PortfolioViewModel @Inject constructor(
    positionRepository: PositionRepository,
    episodes: EpisodeRepository,
    private val market: MarketRepository,
) : ViewModel() {
    private val positions = positionRepository.observePositions()
    private val snapshot = MutableStateFlow(MarketSnapshot())
    private val filter = MutableStateFlow(HoldingFilter.All)
    private val refreshing = MutableStateFlow(false)
    private var pullJob: Job? = null

    /** Each load gets a number; only the newest load may write, so an older (cached) result never wins. */
    private var lastLoad = 0

    private val view = MutableStateFlow(PortfolioView.Positions)
    private val controls = combine(filter, refreshing, view) { f, r, v -> Triple(f, r, v) }

    val state: StateFlow<PortfolioUiState> = combine(
        positions,
        // newest first
        episodes.observeEpisodes(),
        snapshot,
        controls,
    ) { p, history, s, (f, r, v) ->
        val base = portfolioState(p, history.firstOrNull(), s, f, r)
        base.copy(view = v, overview = overviewState(p, history, base.stocks + base.etfs))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PortfolioUiState())

    init {
        viewModelScope.launch {
            positions.distinctUntilChanged().collectLatest { load(it, forceRefresh = false) }
        }
    }

    fun selectFilter(newFilter: HoldingFilter) {
        filter.value = newFilter
    }

    fun selectView(newView: PortfolioView) {
        view.value = newView
    }

    /** Pull to refresh: fetch prices and FX now, whatever the cache age. */
    fun refresh() {
        if (pullJob?.isActive == true) return
        pullJob = viewModelScope.launch {
            refreshing.value = true
            try {
                load(positions.first(), forceRefresh = true)
            } finally {
                refreshing.value = false
            }
        }
    }

    private suspend fun load(list: List<Position>, forceRefresh: Boolean) {
        val number = ++lastLoad
        val loaded = loadPortfolio(market, list, forceRefresh).snapshot
        if (number == lastLoad) snapshot.value = loaded
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
