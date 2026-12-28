package eu.kanade.domain.track.manga.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.itemsBehindTracker
import eu.kanade.domain.track.manga.model.toDbTrack
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.domain.track.manga.model.MangaTrack
import kotlin.math.max

@Inject
class SyncChapterProgressWithTrack(
    private val updateChapter: UpdateChapter,
    private val insertTrack: InsertMangaTrack,
    private val getChaptersByMangaId: GetChaptersByMangaId,
) {

    suspend fun await(
        mangaId: Long,
        remoteTrack: MangaTrack,
        tracker: MangaTracker,
    ) {
        if (tracker !is EnhancedMangaTracker) {
            return
        }

        val sortedChapters = getChaptersByMangaId.await(mangaId)
            .sortedBy { it.chapterNumber }
            .filter { it.isRecognizedNumber }

        val chapterUpdates = sortedChapters
            .filter { chapter -> chapter.chapterNumber <= remoteTrack.lastChapterRead && !chapter.read }
            .map { ChapterUpdate(it.id) { read = true } }

        // only take into account continuous reading
        val localLastRead = sortedChapters.takeWhile { it.read }.lastOrNull()?.chapterNumber ?: 0F
        val lastRead = max(remoteTrack.lastChapterRead, localLastRead.toDouble())
        val updatedTrack = remoteTrack.copy(lastChapterRead = lastRead)

        try {
            tracker.update(updatedTrack.toDbTrack())
            updateChapter.awaitAll(chapterUpdates)
            insertTrack.await(updatedTrack)
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
    }

    // KMK -->

    /**
     * Sync chapter progress with a tracker that isn't an [EnhancedMangaTracker].
     *
     * @return the chapter the entry is now read up to, if anything was marked as read.
     */
    suspend fun sync(mangaId: Long, remoteTrack: MangaTrack, tracker: MangaTracker): Int? {
        val chapters = getChaptersByMangaId.await(mangaId)
            .sortedByDescending { it.sourceOrder }
            .filter { it.isRecognizedNumber }

        val chapterUpdates = itemsBehindTracker(
            chapters,
            remoteTrack.lastChapterRead,
            number = { it.chapterNumber },
            done = { it.read },
        )
            .map { ChapterUpdate(it.id) { read = true } }

        // only take into account continuous reading
        val localLastRead = chapters.sortedBy { it.chapterNumber }
            .takeWhile { it.read }.lastOrNull()?.chapterNumber ?: 0.0
        val lastRead = max(remoteTrack.lastChapterRead, localLastRead)

        try {
            if (lastRead > remoteTrack.lastChapterRead) {
                val updatedTrack = remoteTrack.copy(lastChapterRead = lastRead)
                tracker.update(updatedTrack.toDbTrack())
                insertTrack.await(updatedTrack)
            }
            if (chapterUpdates.isNotEmpty()) {
                updateChapter.awaitAll(chapterUpdates)
                return lastRead.toInt()
            }
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
        return null
    }
    // KMK <--
}
