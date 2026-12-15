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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class EpisodesViewModel @Inject constructor(
    episodes: EpisodeRepository,
    positions: PositionRepository,
) : ViewModel() {
    /** Null while loading. */
    val rows: StateFlow<List<EpisodeRow>?> = combine(episodes.observeEpisodes(), positions.observePositions()) { e, p ->
        episodeRows(e, p)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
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
