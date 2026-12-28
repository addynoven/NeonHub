package eu.kanade.domain.track.anime.store

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.track.anime.service.DelayedAnimeTrackingUpdateJob
import eu.kanade.domain.track.manga.store.DelayedMangaTrackingStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.manga.interactor.GetMangaTracks

/**
 * Manga and anime used to queue their unsent tracker updates in one file, keyed by track id. Moves the anime
 * ones to their own file, once. It must run before either retry job reads the old file, which drops the ids
 * it has no track for.
 */
@Inject
@SingleIn(AppScope::class)
class MoveAnimeTrackingQueue(
    private val oldQueue: DelayedMangaTrackingStore,
    private val animeQueue: DelayedAnimeTrackingStore,
    private val getAnimeTracks: GetAnimeTracks,
    private val getMangaTracks: GetMangaTracks,
    preferenceStore: PreferenceStore,
) {

    private val moved = preferenceStore.getBoolean(Preference.appStateKey("anime_tracking_queue_moved"), false)
    private val mutex = Mutex()

    suspend fun await(context: Context) = mutex.withLock {
        if (moved.get()) return@withLock

        var queued = false
        oldQueue.getMangaItems().forEach {
            val animeTrack = getAnimeTracks.awaitOne(it.trackId) ?: return@forEach
            val progress = it.lastChapterRead.toDouble()
            val isManga = getMangaTracks.awaitOne(it.trackId) != null
            // Both kinds can have this id, and the old file didn't say which one queued it. Both keep it,
            // unless it is further than the anime goes.
            if (isManga && animeTrack.totalEpisodes > 0 && progress > animeTrack.totalEpisodes) return@forEach

            animeQueue.addAnime(it.trackId, progress)
            if (!isManga) oldQueue.removeMangaItem(it.trackId)
            queued = true
        }
        moved.set(true)
        if (queued) DelayedAnimeTrackingUpdateJob.setupTask(context)
    }
}
