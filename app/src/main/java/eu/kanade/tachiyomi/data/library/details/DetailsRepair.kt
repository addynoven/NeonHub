package eu.kanade.tachiyomi.data.library.details

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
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
        mangaSources.map { it.id }.distinct()
            .filterNot { it == LocalMangaSource.ID || it == LocalNovelSource.ID }
            .chunked(IDS_PER_QUERY)
            .forEach { database.mangaQueries.markDetailsMissing(it) }
        animeSourceManager.getAll().map { it.id }
            .filterNot { it == LocalAnimeSource.ID }
            .chunked(IDS_PER_QUERY)
            .forEach { animeDatabase.animesQueries.markDetailsMissing(it) }
    }
}

/** SQLite on Android 11 and older takes no more than 999 values in one statement. */
private const val IDS_PER_QUERY = 500

/** Runs the repair; a failure is logged and answered with false, so it never takes its caller down. */
suspend fun DetailsRepair.awaitLogged(): Boolean = try {
    await()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logcat(LogPriority.ERROR, e) { "Could not repair titles with missing details" }
    false
}
