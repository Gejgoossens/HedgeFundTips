package app.hedgefundtips.data.system

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** The single periodic background job (ADR 0007), about every 12 hours when there is a network. */
@HiltWorker
class EpisodeSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runner: EpisodeSyncRunner,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = if (runner.run()) Result.success() else Result.retry()

    companion object {
        private const val NAME = "episode-sync"
        private const val INTERVAL_HOURS = 12L

        /** Safe to call on every app start: KEEP leaves an already scheduled job alone. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<EpisodeSyncWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
