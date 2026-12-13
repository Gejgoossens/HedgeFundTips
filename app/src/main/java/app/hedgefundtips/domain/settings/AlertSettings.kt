package app.hedgefundtips.domain.settings

import kotlinx.coroutines.flow.Flow

/** The owner's switches for alerts. Headwind alerts are on by default. */
interface AlertSettings {
    fun observeHeadwindAlerts(): Flow<Boolean>

    suspend fun setHeadwindAlerts(enabled: Boolean)
}
