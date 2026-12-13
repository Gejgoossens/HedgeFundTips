package app.hedgefundtips.ui.portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.domain.market.MarketRepository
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
import kotlinx.coroutines.flow.map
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

    val state: StateFlow<PortfolioUiState> = combine(
        positions,
        episodes.observeEpisodes().map { it.firstOrNull() },
        snapshot,
        filter,
        refreshing,
    ) { p, latest, s, f, r -> portfolioState(p, latest, s, f, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PortfolioUiState())

    init {
        viewModelScope.launch {
            positions.distinctUntilChanged().collectLatest { snapshot.value = loadPortfolio(market, it).snapshot }
        }
    }

    fun selectFilter(newFilter: HoldingFilter) {
        filter.value = newFilter
    }

    /** Pull to refresh: fetch prices and FX now, whatever the cache age. */
    fun refresh() {
        if (pullJob?.isActive == true) return
        pullJob = viewModelScope.launch {
            refreshing.value = true
            try {
                snapshot.value = loadPortfolio(market, positions.first(), forceRefresh = true).snapshot
            } finally {
                refreshing.value = false
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
