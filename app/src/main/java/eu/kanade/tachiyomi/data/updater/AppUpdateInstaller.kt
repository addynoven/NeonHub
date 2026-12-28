// The install session and its status callback follow Komikku's AppUpdateDownloadJob and AppUpdateBroadcast
// (https://github.com/komikku-app/komikku, Apache License 2.0)
package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.util.system.notify
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.tail.TLMR
import java.io.File

/**
 * Downloads an update and hands it to the system installer. Android only skips the confirmation when the app
 * already installed itself once; otherwise the user gets a notification to confirm.
 */
object AppUpdateInstaller {

    suspend fun downloadAndInstall(context: Context, network: NetworkHelper, downloadLink: String) = withIOContext {
        val apk = File(context.externalCacheDir, "auto-update.apk")
        network.client.newCall(GET(downloadLink)).awaitSuccess().use { response ->
            apk.outputStream().use { response.body.byteStream().copyTo(it) }
        }

        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("package", 0, apk.length()).use { output ->
                apk.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            apk.delete()
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, AppUpdateInstallReceiver::class.java),
                // The installer adds the status to the intent
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(callback.intentSender)
        }
    }
}

class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?: return
                val pending = PendingIntent.getActivity(
                    context,
                    0,
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                context.notify(Notifications.ID_APP_UPDATE, Notifications.CHANNEL_APP_UPDATE) {
                    setContentTitle(context.stringResource(TLMR.strings.notification_app_update_ready))
                    setSmallIcon(R.drawable.ic_system_update_alt_white_24dp)
                    setContentIntent(pending)
                    setAutoCancel(true)
                    setPriority(NotificationCompat.PRIORITY_LOW)
                }
            }

            PackageInstaller.STATUS_SUCCESS -> Unit

            else -> logcat(LogPriority.ERROR) {
                "Automatic update failed: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}"
            }
        }
    }
}
