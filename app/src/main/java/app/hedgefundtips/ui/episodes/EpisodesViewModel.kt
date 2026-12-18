package app.hedgefundtips.ui.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.episodes.EpisodeRepository
import app.hedgefundtips.ui.navigation.EpisodeRoute
import app.hedgefundtips.ui.navigation.MentionRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class EpisodesViewModel @Inject constructor(
    private val episodes: EpisodeRepository,
    positions: PositionRepository,
) : ViewModel() {
    /** Null while loading. */
    val rows: StateFlow<List<EpisodeRow>?> = combine(episodes.observeEpisodes(), positions.observePositions()) { e, p ->
        episodeRows(e, p)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val refreshingState = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = refreshingState.asStateFlow()
    private var syncJob: Job? = null

    /**
     * Pull to refresh (#41): sync episodes now. New episodes and episodes the pipeline summarised again (changed sha)
     * are fetched; the list and the holding matches update through [rows]. No notification, as when Today syncs.
     */
    fun refresh() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            refreshingState.value = true
            try {
                episodes.sync()
            } finally {
                refreshingState.value = false
            }
        }
    }
}

@HiltViewModel
class EpisodeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    episodes: EpisodeRepository,
    positions: PositionRepository,
) : ViewModel() {
    private val number = savedStateHandle.toRoute<EpisodeRoute>().number

    val state: StateFlow<EpisodeDetailState> =
        combine(episodes.observeEpisode(number), positions.observePositions()) { episode, p ->
            if (episode == null) EpisodeDetailState.NotFound else EpisodeDetailState.Loaded(episodeDetail(episode, p))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EpisodeDetailState.Loading)
}

@HiltViewModel
class MentionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    episodes: EpisodeRepository,
    positions: PositionRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<MentionRoute>()

    val state: StateFlow<MentionState> =
        combine(episodes.observeEpisodes(), positions.observePositions()) { e, p ->
            mentionDetail(route.episode, route.ticker, e, p)?.let { MentionState.Loaded(it) } ?: MentionState.NotFound
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MentionState.Loading)
}
