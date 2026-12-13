package app.hedgefundtips.data.system

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import app.hedgefundtips.domain.episodes.NotificationState
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class DataStoreNotificationState @Inject constructor(
    private val store: DataStore<Preferences>,
) : NotificationState {
    override suspend fun lastNotifiedEpisode(): Int? = store.data.first()[LAST_NOTIFIED]

    override suspend fun setLastNotifiedEpisode(number: Int) {
        store.edit { it[LAST_NOTIFIED] = number }
    }

    private companion object {
        val LAST_NOTIFIED = intPreferencesKey("last_notified_episode")
    }
}
