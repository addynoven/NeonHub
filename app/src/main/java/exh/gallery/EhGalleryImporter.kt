package exh.gallery

import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga

/** Adds galleries and other linked entries to the library. It only ever adds: nothing saved is changed or removed. */
@Inject
class EhGalleryImporter(
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateManga: UpdateManga,
    private val syncChaptersWithSource: SyncChaptersWithSource,
) {
    /** Returns false when the entry was already in the library. */
    suspend fun add(source: MangaSource, url: String): Boolean {
        // Look it up by url first so an existing favourite costs no request.
        val local = local(source, url)
        if (local.favorite) return false

        val manga = store(source, url)
        check(updateManga.awaitUpdateFavorite(manga.id, true))
        return true
    }

    /** Fetches the entry and its chapters into the database without adding it to the library. */
    suspend fun store(source: MangaSource, url: String): Manga {
        val request = request(url)
        val local = local(source, url)
        val update = source.getMangaUpdate(request, emptyList(), fetchDetails = true, fetchChapters = true)
        val details = update.manga.also { it.url = url }
        updateManga.awaitUpdateFromSource(local, details, manualFetch = false)
        val manga = networkToLocalManga.await(details.toDomainManga(source.id))
        syncChaptersWithSource.await(update.chapters, manga, source, false)
        return manga
    }

    private suspend fun local(source: MangaSource, url: String) =
        networkToLocalManga.await(request(url).toDomainManga(source.id))

    private fun request(url: String) = SManga.create().apply {
        this.url = url
        title = ""
    }
}
