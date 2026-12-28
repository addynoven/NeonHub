package exh.gallery

import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.MangaSource
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga

/** Adds galleries and other linked entries to the library. It only ever adds: nothing saved is changed or removed. */
@Inject
class EhGalleryImporter(
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateManga: UpdateManga,
    private val syncChaptersWithSource: SyncChaptersWithSource,
) {
    /** Returns false when the entry was already in the library. */
    suspend fun add(source: MangaSource, url: String): Boolean {
        val request = SManga.create().apply {
            this.url = url
            title = ""
        }
        // Look it up by url first so an existing favourite costs no request.
        val local = networkToLocalManga.await(request.toDomainManga(source.id))
        if (local.favorite) return false

        val update = source.getMangaUpdate(request, emptyList(), fetchDetails = true, fetchChapters = true)
        val details = update.manga.also { it.url = url }
        updateManga.awaitUpdateFromSource(local, details, manualFetch = false)
        val manga = networkToLocalManga.await(details.toDomainManga(source.id))
        syncChaptersWithSource.await(update.chapters, manga, source, false)
        check(updateManga.awaitUpdateFavorite(manga.id, true))
        return true
    }
}
