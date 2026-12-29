package eu.kanade.domain.track.auto

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.service.TrackPreferences
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Where adding to the library and reading or watching hand entries to auto-tracking. */
@Inject
class AutoTrackQueue(
    private val context: Context,
    private val preferences: TrackPreferences,
    private val store: AutoTrackStore,
) {

    fun manga(mangaId: Long) = request(AutoTrackEntry(AutoTrackType.MANGA, mangaId))

    fun anime(animeId: Long) = request(AutoTrackEntry(AutoTrackType.ANIME, animeId))

    private fun request(entry: AutoTrackEntry) {
        if (!preferences.autoTrack.get() || store.isSettled(entry)) return
        if (store.triedRecently(entry, System.currentTimeMillis())) return
        store.addPending(entry)
        logcat(LogPriority.INFO) { "Auto-track queued ${entry.key}" }
        AutoTrackJob.schedule(context)
    }
}
