package exh.eh

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.Inject
import exh.favorites.GalleryId
import tachiyomi.data.handlers.manga.MangaDatabaseHandler

/**
 * Moves a library entry to the entry of its gallery's newer version: reading progress, bookmark, history,
 * categories, tracking, reader settings and notes. One transaction: all of it happens, or none of it.
 * The old entry only leaves the library as the last step of that transaction; it is not deleted and neither
 * are its downloads.
 */
@Inject
class EhGalleryMover(private val handler: MangaDatabaseHandler) {

    /**
     * [carryRead] is off when the newer version has pages the old one did not, so that it is not marked as
     * finished; the page reached is carried either way.
     */
    suspend fun move(
        oldMangaId: Long,
        newMangaId: Long,
        oldGallery: GalleryId,
        newGallery: GalleryId,
        carryRead: Boolean,
        now: Long = System.currentTimeMillis(),
    ) {
        require(oldMangaId != newMangaId)
        handler.await(inTransaction = true) {
            val favoriteAt = ehQueries.getFavoriteAt(oldMangaId).awaitAsOneOrNull()?.user_favorite_at
                ?: error("The old entry is not in the library")
            val oldChapters = ehQueries.getChapterState(oldMangaId).awaitAsList()
            val new = ehQueries.getChapterState(newMangaId).awaitAsList().singleOrNull()
                ?: error("The new version has no chapter to move to")

            val read = carryRead && oldChapters.isNotEmpty() && oldChapters.all { it.user_read }
            chapterQueries.update(
                userRead = new.user_read || read,
                userBookmark = new.user_bookmark || oldChapters.any { it.user_bookmark },
                userLastPageRead = maxOf(new.user_last_page_read, oldChapters.maxOfOrNull { it.user_last_page_read } ?: 0L),
                stateDateFetch = null,
                userDateUploadOverride = null,
                id = new.id,
            )

            ehQueries.moveHistory(newChapterId = new.id, oldMangaId = oldMangaId)
            ehQueries.deleteHistoryByMangaId(oldMangaId)
            ehQueries.copyCategories(newMangaId = newMangaId, oldMangaId = oldMangaId)
            ehQueries.deleteCategories(oldMangaId)
            ehQueries.copyTracks(newMangaId = newMangaId, oldMangaId = oldMangaId)
            ehQueries.deleteTracks(oldMangaId)
            ehQueries.addAlternative(oldGallery.gid, oldGallery.token, newGallery.gid, newGallery.token)
            ehQueries.setGalleryCheck(newMangaId, now, 0L)

            ehQueries.adoptLibraryState(favoriteAt = favoriteAt, oldMangaId = oldMangaId, newMangaId = newMangaId)
            ehQueries.setLibraryState(favoriteAt = null, id = oldMangaId)
        }
    }
}
