package eu.kanade.tachiyomi.ui.reader

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.R

/**
 * Keeps novel read-aloud alive with the screen off and puts its controls in a notification. The reader
 * still does the speaking; taps here are handed back to it through [onCommand].
 *
 * The notification and its actions are adapted from Hayai's NovelTtsPlaybackService
 * (https://github.com/HayaiApp/hayai, Apache-2.0).
 */
class NovelTtsService : Service() {

    enum class Command { PREVIOUS, TOGGLE, NEXT, STOP }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = intent?.getStringExtra(EXTRA_COMMAND)?.let(Command::valueOf)
        if (command != null) {
            onCommand?.invoke(command) ?: stopSelf()
        } else if (intent != null) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification(this, intent),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                },
            )
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "novel_read_aloud"
        private const val NOTIFICATION_ID = 7104
        private const val EXTRA_COMMAND = "command"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_CHAPTER = "chapter"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_MANGA_ID = "manga_id"
        private const val EXTRA_CHAPTER_ID = "chapter_id"

        /** Set by the reader while it is open. */
        var onCommand: ((Command) -> Unit)? = null

        private var running = false

        /** Starts the service, or refreshes its notification. The first call must come from the foreground. */
        fun show(context: Context, title: String, chapter: String, playing: Boolean, mangaId: Long, chapterId: Long) {
            val intent = Intent(context, NovelTtsService::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_CHAPTER, chapter)
                .putExtra(EXTRA_PLAYING, playing)
                .putExtra(EXTRA_MANGA_ID, mangaId)
                .putExtra(EXTRA_CHAPTER_ID, chapterId)
            if (running) {
                context.getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, notification(context, intent))
            } else {
                running = true
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun hide(context: Context) {
            if (!running) return
            running = false
            context.stopService(Intent(context, NovelTtsService::class.java))
        }

        private fun notification(context: Context, state: Intent): android.app.Notification {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Novel read-aloud", NotificationManager.IMPORTANCE_LOW),
                )
            }
            val playing = state.getBooleanExtra(EXTRA_PLAYING, false)
            val open = PendingIntent.getActivity(
                context,
                0,
                NovelReaderActivity.newIntent(
                    context,
                    state.getLongExtra(EXTRA_MANGA_ID, -1),
                    state.getLongExtra(EXTRA_CHAPTER_ID, -1),
                ).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            fun action(command: Command) = PendingIntent.getService(
                context,
                command.ordinal + 1,
                Intent(context, NovelTtsService::class.java).putExtra(EXTRA_COMMAND, command.name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_play_arrow_24dp)
                .setContentTitle(state.getStringExtra(EXTRA_TITLE))
                .setContentText(state.getStringExtra(EXTRA_CHAPTER))
                .setContentIntent(open)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(R.drawable.ic_skip_previous_24dp, "Previous", action(Command.PREVIOUS))
                .addAction(
                    if (playing) R.drawable.ic_pause_24dp else R.drawable.ic_play_arrow_24dp,
                    if (playing) "Pause" else "Resume",
                    action(Command.TOGGLE),
                )
                .addAction(R.drawable.ic_skip_next_24dp, "Next", action(Command.NEXT))
                .addAction(R.drawable.ic_close_24dp, "Stop", action(Command.STOP))
                .build()
        }
    }
}
