package eu.kanade.tachiyomi.data.library.details

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import kotlinx.coroutines.flow.first
import tachiyomi.data.Database
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.mi.data.AnimeDatabase
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.entries.manga.LocalMangaSource

/**
 * Older versions marked a title's details as loaded after only listing its episodes or chapters, so it was never
 * asked for them. This puts such titles back to "details missing"; opening one, or a library update, loads them.
 *
 * Titles from local files are left alone, and so are those whose extension isn't installed: asking for their
 * details would only show an error.
 */
@Inject
class DetailsRepair(
    private val database: Database,
    private val animeDatabase: AnimeDatabase,
    private val mangaSourceManager: MangaSourceManager,
    private val animeSourceManager: AnimeSourceManager,
) {

    suspend fun await() {
        // Both wait for the extensions to have loaded
        animeSourceManager.isInitialized.first { it }
        val mangaSources = mangaSourceManager.getCatalogueSources() + mangaSourceManager.getOnlineSources()
        database.mangaQueries.markDetailsMissing(
            mangaSources.map { it.id }.distinct()
                .filterNot { it == LocalMangaSource.ID || it == LocalNovelSource.ID },
        )
        animeDatabase.animesQueries.markDetailsMissing(
            animeSourceManager.getAll().map { it.id }.filterNot { it == LocalAnimeSource.ID },
        )
    }
}
