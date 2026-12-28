package eu.kanade.tachiyomi.data.updater

import kotlinx.coroutines.CancellationException
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.common.Constants
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.updaterEnabled
import eu.kanade.tachiyomi.util.system.workManager
import logcat.LogPriority
import mihon.app.di.appGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.i18n.tail.TLMR
import java.util.concurrent.TimeUnit

/**
 * Checks GitHub once a day for a newer app release and posts one notification per new version.
 * Tapping it opens the app straight onto the existing update screen.
 */
class AppUpdateCheckJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val graph = applicationContext.appGraph
        val basePreferences = graph.basePreferences
        if (!updaterEnabled || !basePreferences.backgroundUpdateCheck.get()) return Result.success()

        val result = try {
            graph.updateChecker.checkForUpdate()
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Background app update check failed" }
            return Result.retry()
        }

        val lastNotified = basePreferences.lastNotifiedAppUpdate.get()
        if (shouldNotifyAppUpdate(updaterEnabled, basePreferences.backgroundUpdateCheck.get(), result, lastNotified)) {
            val release = (result as GetApplicationRelease.Result.NewUpdate).release
            notifyUpdate(applicationContext, release)
            // KMK -->
            if (basePreferences.autoInstallUpdates.get()) {
                try {
                    AppUpdateInstaller.downloadAndInstall(applicationContext, graph.networkHelper, release.downloadLink)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // The notification above still lets the update be installed by hand
                    logcat(LogPriority.WARN, e) { "Automatic app update failed" }
                }
            }
            // KMK <--
            basePreferences.lastNotifiedAppUpdate.set(release.version)
        }
        return Result.success()
    }

    private fun notifyUpdate(context: Context, release: tachiyomi.domain.release.model.Release) {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Constants.ACTION_APP_UPDATE
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(Constants.APP_UPDATE_VERSION_EXTRA, release.version)
            putExtra(Constants.APP_UPDATE_INFO_EXTRA, release.info)
            putExtra(Constants.APP_UPDATE_RELEASE_LINK_EXTRA, release.releaseLink)
            putExtra(Constants.APP_UPDATE_DOWNLOAD_LINK_EXTRA, release.downloadLink)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val version = release.version.removePrefix("v")
        // notify() silently skips when POST_NOTIFICATIONS is not granted
        context.notify(Notifications.ID_APP_UPDATE, Notifications.CHANNEL_APP_UPDATE) {
            setContentTitle(context.stringResource(TLMR.strings.notification_app_update_title, version))
            setContentText(context.stringResource(TLMR.strings.notification_app_update_text))
            setSmallIcon(R.drawable.ic_system_update_alt_white_24dp)
            setContentIntent(pendingIntent)
            setAutoCancel(true)
            setOnlyAlertOnce(true)
            setPriority(NotificationCompat.PRIORITY_LOW)
        }
    }

    companion object {
        private const val TAG = "AppUpdateCheck"

        /** Schedules the daily check when [enabled] and the updater is available, cancels it otherwise. */
        fun sync(context: Context, enabled: Boolean) {
            if (enabled && updaterEnabled) setupTask(context) else cancelTask(context)
        }

        private fun setupTask(context: Context) {
            val constraints = Constraints(
                requiredNetworkType = NetworkType.CONNECTED,
                requiresBatteryNotLow = true,
            )
            val request = PeriodicWorkRequestBuilder<AppUpdateCheckJob>(
                repeatInterval = 24,
                repeatIntervalTimeUnit = TimeUnit.HOURS,
                flexTimeInterval = 4,
                flexTimeIntervalUnit = TimeUnit.HOURS,
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun cancelTask(context: Context) {
            context.workManager.cancelUniqueWork(TAG)
            context.cancelNotification(Notifications.ID_APP_UPDATE)
        }
    }
}
