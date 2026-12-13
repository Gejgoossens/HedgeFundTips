package app.hedgefundtips.domain.episodes

/** Remembers the highest episode number that has been handled for notifications. */
interface NotificationState {
    suspend fun lastNotifiedEpisode(): Int?

    suspend fun setLastNotifiedEpisode(number: Int)
}
