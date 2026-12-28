package exh.eh

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateNotifier
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.isConnectedToWifi
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import exh.favorites.EhFavoritesStore
import exh.favorites.EhToolsLock
import exh.favorites.GalleryCheck
import exh.source.EHentaiSource
import exh.source.ExhPreferences
import exh.util.ThrottleManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetMangaFavorites
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.days

/**
 * Looks for newer versions of the library's galleries, after Komikku's EHentaiUpdateWorker: at most
 * [UPDATES_PER_RUN] a run, the longest unchecked first, none checked more than once a day, and the run stops
 * after [MAX_FAILURES] failures.
 */
class EhUpdateWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var exhPreferences: ExhPreferences

    @Inject private lateinit var securityPreferences: SecurityPreferences

    @Inject private lateinit var sourcePreferences: SourcePreferences

    @Inject private lateinit var sourceManager: MangaSourceManager

    @Inject private lateinit var getMangaFavorites: GetMangaFavorites

    @Inject private lateinit var store: EhFavoritesStore

    @Inject private lateinit var updater: EhGalleryUpdater

    @Inject private lateinit var libraryNotifier: MangaLibraryUpdateNotifier

    private val notifier by lazy {
        EhUpdateNotifier(context, securityPreferences.hideNotificationContent.get())
    }

    override suspend fun doWork(): Result {
        graph.inject(this)
        if (exhPreferences.updateFrequency().get() <= 0 || !exhPreferences.toolsAvailable()) return Result.success()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P &&
            DEVICE_ONLY_ON_WIFI in exhPreferences.updateRestrictions().get() &&
            !context.isConnectedToWifi()
        ) {
            return Result.success()
        }
        // A favourites sync is running: the next period will do
        if (!EhToolsLock.mutex.tryLock()) return Result.success()
        try {
            setForegroundSafely()
            update()
        } finally {
            EhToolsLock.mutex.unlock()
            notifier.cancelProgress()
        }
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            Notifications.ID_EHENTAI_PROGRESS,
            notifier.progress.build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    private suspend fun update() {
        val checks = store.galleryChecks()
        val now = System.currentTimeMillis()
        val due = getMangaFavorites.await()
            .filter { it.source in SOURCE_IDS }
            .filter { manga ->
                val check = checks[manga.id] ?: return@filter true
                !check.aged && now - check.lastUpdateCheck >= 1.days.inWholeMilliseconds
            }
            .sortedBy { checks[it.id]?.lastUpdateCheck ?: 0L }

        val batch = due.take(UPDATES_PER_RUN)
        val throttle = ThrottleManager()
        val outcomes = mutableListOf<EhUpdateOutcome>()
        var failures = 0
        var checked = 0
        for ((index, manga) in batch.withIndex()) {
            if (isStopped || failures > MAX_FAILURES) break
            // Off, or a source the user has switched off
            val source = sourceManager.get(manga.source) as? EHentaiSource ?: continue
            if (manga.source.toString() in sourcePreferences.disabledSources.get()) continue
            notifier.showProgress(index, batch.size)
            try {
                outcomes += updater.check(manga, source, throttle::throttle)
                checked++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures++
                // To the back of the queue, so galleries that always fail cannot block the others
                store.setGalleryCheck(manga.id, GalleryCheck(System.currentTimeMillis(), aged = false))
                logcat(LogPriority.ERROR, e) { "Could not check entry ${manga.id} for a newer version" }
            }
        }

        exhPreferences.updateStats().set("$now:$checked:${due.size}")
        val moved = outcomes.filterIsInstance<EhUpdateOutcome.Moved>()
        if (moved.isNotEmpty()) {
            libraryNotifier.showUpdateNotifications(moved.map { it.manga to arrayOf(it.chapter) })
        }
        notifier.showKept(outcomes)
    }

    companion object {
        const val UPDATES_PER_RUN = 50
        private const val MAX_FAILURES = 5
        private const val TAG = "EhGalleryUpdate"
        private val SOURCE_IDS = setOf(EHentaiSource.EHENTAI_SOURCE_ID, EHentaiSource.EXHENTAI_SOURCE_ID)

        /** Schedules the checker, or removes it when the frequency is "never". */
        fun setupTask(context: Context, prefInterval: Int? = null, prefRestrictions: Set<String>? = null) {
            val preferences = context.appGraph.exhPreferences
            val interval = prefInterval ?: preferences.updateFrequency().get()
            if (interval <= 0) {
                context.workManager.cancelUniqueWork(TAG)
                return
            }
            val restrictions = prefRestrictions ?: preferences.updateRestrictions().get()
            val networkRequest = NetworkRequest.Builder().apply {
                removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                if (DEVICE_ONLY_ON_WIFI in restrictions) addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            }.build()
            val constraints = Constraints.Builder()
                // 'networkRequest' only applies to Android 9+, otherwise 'networkType' is used
                .setRequiredNetworkRequest(networkRequest, NetworkType.CONNECTED)
                .setRequiresCharging(DEVICE_CHARGING in restrictions)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<EhUpdateWorker>(
                interval.toLong(),
                TimeUnit.HOURS,
                10,
                TimeUnit.MINUTES,
            )
                .addTag(TAG)
                .setConstraints(constraints)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
