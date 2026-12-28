package exh.eh

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_LOW
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.buildNotificationChannel
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.tail.TLMR

/**
 * Notifications of the gallery update checker. Titles are only named where the app's hide content setting
 * allows it. The channel is made here, so it only exists once the checker has run.
 */
class EhUpdateNotifier(private val context: Context, private val hideContent: Boolean) {

    init {
        NotificationManagerCompat.from(context).createNotificationChannel(
            buildNotificationChannel(Notifications.CHANNEL_EHENTAI, IMPORTANCE_LOW) {
                setName(context.stringResource(TLMR.strings.pref_category_ehentai))
                setShowBadge(false)
            },
        )
    }

    val progress = context.notificationBuilder(Notifications.CHANNEL_EHENTAI) {
        setContentTitle(context.stringResource(TLMR.strings.eh_update_checking))
        setSmallIcon(R.drawable.ic_refresh_24dp)
        setOngoing(true)
        setOnlyAlertOnce(true)
    }

    fun showProgress(current: Int, total: Int) {
        context.notify(Notifications.ID_EHENTAI_PROGRESS, progress.setProgress(total, current, false).build())
    }

    /** Entries whose old downloads stay on the device, or that wait for the user. */
    fun showKept(outcomes: List<EhUpdateOutcome>) {
        val lines = outcomes.mapNotNull { outcome ->
            when {
                outcome is EhUpdateOutcome.Moved && outcome.oldDownloadsKept ->
                    outcome.manga.title to TLMR.strings.eh_update_downloads_kept
                outcome is EhUpdateOutcome.Held && outcome.reason == EhUpdateOutcome.Reason.DOWNLOADED ->
                    outcome.manga.title to TLMR.strings.eh_update_held_downloaded
                outcome is EhUpdateOutcome.Held ->
                    outcome.manga.title to TLMR.strings.eh_update_held_merged
                else -> null
            }
        }.map { (title, reason) ->
            val text = context.stringResource(reason)
            if (hideContent) text else "$title: $text"
        }.distinct()
        if (lines.isEmpty()) return

        context.notify(Notifications.ID_EHENTAI_KEPT, Notifications.CHANNEL_EHENTAI) {
            setContentTitle(context.stringResource(TLMR.strings.eh_update_needs_attention))
            setContentText(lines.first())
            setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            setSmallIcon(R.drawable.ic_refresh_24dp)
        }
    }

    fun cancelProgress() {
        context.cancelNotification(Notifications.ID_EHENTAI_PROGRESS)
    }
}
