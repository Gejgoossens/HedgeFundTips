package app.hedgefundtips.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.domain.settings.AlertSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

/** [headwindAlerts] is null while loading. */
data class SettingsUiState(val headwindAlerts: Boolean? = null)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: AlertSettings,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> = settings.observeHeadwindAlerts()
        .map { SettingsUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    fun setHeadwindAlerts(enabled: Boolean) {
        viewModelScope.launch { settings.setHeadwindAlerts(enabled) }
    }
}
