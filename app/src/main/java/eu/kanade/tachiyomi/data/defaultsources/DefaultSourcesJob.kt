package eu.kanade.tachiyomi.data.defaultsources

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.util.system.workManager
import mihon.app.di.appGraph
import java.util.concurrent.TimeUnit

/**
 * Retries a pending first-run setup and updates the sources the app installed itself (never ones the user
 * installed).
 */
class DefaultSourcesJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            applicationContext.appGraph.defaultSourcesManager.updateManaged()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DefaultSourcesUpdate"

        fun setupTask(context: Context) {
            val request = PeriodicWorkRequestBuilder<DefaultSourcesJob>(12, TimeUnit.HOURS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .addTag(TAG)
                .build()
            // UPDATE, not KEEP: WorkManager stores the worker's class name, and installs from before this class
            // moved would keep pointing at the old one
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
