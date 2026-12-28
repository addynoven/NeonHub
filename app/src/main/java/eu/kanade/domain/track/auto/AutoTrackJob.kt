package eu.kanade.domain.track.auto

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.TimeUnit

/** Links waiting entries one at a time once there is a network, so adding many at once is no burst. */
class AutoTrackJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject lateinit var autoTracker: AutoTracker

    @Inject lateinit var store: AutoTrackStore

    override suspend fun doWork(): Result {
        graph.inject(this)

        val attempted = mutableSetOf<AutoTrackEntry>()
        var failed = false
        withIOContext {
            while (true) {
                val entry = store.pendingEntries().firstOrNull { it !in attempted } ?: break
                attempted += entry
                try {
                    autoTracker.run(entry)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                    logcat(LogPriority.WARN, e) { "Auto-track will retry ${entry.key}" }
                }
            }
        }
        // Entries still pending after the last retry are picked up by the next request
        return if (failed && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    companion object {
        private const val TAG = "AutoTrack"
        private const val MAX_RETRIES = 5

        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<AutoTrackJob>()
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.KEEP, request)
        }
    }
}
