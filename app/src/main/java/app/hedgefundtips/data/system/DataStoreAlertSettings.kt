package app.hedgefundtips.data.system

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import app.hedgefundtips.domain.settings.AlertSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreAlertSettings @Inject constructor(
    private val store: DataStore<Preferences>,
) : AlertSettings {
    override fun observeHeadwindAlerts(): Flow<Boolean> =
        store.data.map { it[HEADWIND_ALERTS] ?: true }.distinctUntilChanged()

    override suspend fun setHeadwindAlerts(enabled: Boolean) {
        store.edit { it[HEADWIND_ALERTS] = enabled }
    }

    private companion object {
        val HEADWIND_ALERTS = booleanPreferencesKey("headwind_alerts")
    }
}
