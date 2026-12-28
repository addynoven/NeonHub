package exh.favorites

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.zacsweers.metro.Inject
import exh.source.EHentaiSource
import tachiyomi.data.handlers.manga.MangaDatabaseHandler

/** A gallery in the library, as one or more entries (E-Hentai and ExHentai are separate sources). */
data class LibraryGallery(val mangaId: Long, val id: GalleryId, val title: String, val categories: Set<Long>)

/** What the favourites sync keeps in the database. */
@Inject
class EhFavoritesStore(private val handler: MangaDatabaseHandler) {

    suspend fun snapshot(): List<EhFavorite> = handler.await {
        ehQueries.getSnapshot { gid, token, title, category ->
            EhFavorite(GalleryId(gid, token), title, category.toInt())
        }.awaitAsList()
    }

    suspend fun saveSnapshot(entries: List<EhFavorite>): Unit = handler.await(inTransaction = true) {
        ehQueries.clearSnapshot()
        entries.forEach {
            ehQueries.insertSnapshot(it.id.gid, it.id.token, it.title, it.folder.toLong())
        }
    }

    /** Forgets what was agreed on, so that the next sync removes nothing on either side. */
    suspend fun reset(): Unit = handler.await(inTransaction = true) {
        ehQueries.clearSnapshot()
        ehQueries.clearFolders()
    }

    suspend fun aliases(): Map<GalleryId, GalleryId> = handler.await {
        ehQueries.getAlternatives { gid, token, otherGid, otherToken ->
            GalleryId(gid, token) to GalleryId(otherGid, otherToken)
        }.awaitAsList().toMap()
    }

    suspend fun libraryGalleries(): List<LibraryGallery> = handler.await(inTransaction = true) {
        val sources = listOf(EHentaiSource.EHENTAI_SOURCE_ID, EHentaiSource.EXHENTAI_SOURCE_ID)
        val categories = ehQueries.getLibraryGalleryCategories(sources) { mangaId, categoryId -> mangaId to categoryId }
            .awaitAsList()
            .groupBy({ it.first }, { it.second })
        ehQueries.getLibraryGalleries(sources).awaitAsList().mapNotNull { row ->
            GalleryId.fromUrl(row.remote_url)?.let {
                LibraryGallery(row.id, it, row.remote_title, categories[row.id].orEmpty().toSet())
            }
        }
    }

    /**
     * Which category stands for which folder. A folder without one takes the category of the same name, if
     * there is one; none is renamed or created here.
     */
    suspend fun folderCategories(folderNames: List<String>): Map<Int, Long> = handler.await(inTransaction = true) {
        val known = ehQueries.getFolders { folder, categoryId -> folder.toInt() to categoryId }
            .awaitAsList()
            .toMap()
            .toMutableMap()
        val categories = categoryQueries.getCategories { id, name, _, _, _, _ -> id to name }
            .awaitAsList()
            .filter { it.first > 0 }
        folderNames.forEachIndexed { folder, name ->
            if (folder in known) return@forEachIndexed
            val match = categories.firstOrNull { it.second.equals(name, ignoreCase = true) && it.first !in known.values }
                ?: return@forEachIndexed
            ehQueries.setFolder(folder.toLong(), match.first)
            known[folder] = match.first
        }
        known
    }

    suspend fun createFolderCategory(folder: Int, name: String): Long = handler.await(inTransaction = true) {
        categoryQueries.insert(name = name, flags = 0)
        val id = categoryQueries.getUserCategoryIds().awaitAsList().max()
        ehQueries.setFolder(folder.toLong(), id)
        id
    }

    /** Puts the entry in [categoryId] and takes it out of the other folder categories; others are left alone. */
    suspend fun moveToCategory(mangaId: Long, categoryId: Long, folderCategories: Collection<Long>): Unit =
        handler.await(inTransaction = true) {
            folderCategories.filter { it != categoryId }.forEach { ehQueries.removeGalleryCategory(mangaId, it) }
            ehQueries.addGalleryCategory(mangaId, categoryId)
        }

    suspend fun removeFromLibrary(mangaId: Long, folderCategories: Collection<Long>): Unit =
        handler.await(inTransaction = true) {
            folderCategories.forEach { ehQueries.removeGalleryCategory(mangaId, it) }
            ehQueries.setLibraryState(favoriteAt = null, id = mangaId)
        }

    /** When each entry's gallery was last checked for a newer version, and whether it still needs checking. */
    suspend fun galleryChecks(): Map<Long, GalleryCheck> = handler.await {
        ehQueries.getGalleryChecks { mangaId, lastCheck, aged -> mangaId to GalleryCheck(lastCheck, aged != 0L) }
            .awaitAsList()
            .toMap()
    }

    suspend fun setGalleryCheck(mangaId: Long, check: GalleryCheck) = handler.await {
        ehQueries.setGalleryCheck(mangaId, check.lastUpdateCheck, if (check.aged) 1L else 0L)
        Unit
    }

    suspend fun categoryNames(mangaId: Long): List<String> = handler.await {
        categoryQueries.getCategoriesByMangaId(mangaId) { _, name, _, _, _, _ -> name }.awaitAsList()
    }
}

data class GalleryCheck(val lastUpdateCheck: Long, val aged: Boolean)
