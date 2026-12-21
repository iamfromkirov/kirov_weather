package ru.kirov.weather

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (Loader.refreshAll(applicationContext) > 0) Result.success() else Result.retry()

    companion object {
        private val network = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(c: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.HOURS)
                .setConstraints(network).build()
            WorkManager.getInstance(c)
                .enqueueUniquePeriodicWork("hourly", ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun once(c: Context) {
            val request = OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(network).build()
            WorkManager.getInstance(c)
                .enqueueUniqueWork("once", ExistingWorkPolicy.KEEP, request)
        }
    }
}
