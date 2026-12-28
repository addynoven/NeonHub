package eu.kanade.tachiyomi.data.download

import android.content.Context
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadProvider
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadProvider
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.runBlocking
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.entries.anime.AnimeMapper.mapAnime
import tachiyomi.data.entries.manga.MangaMapper.mapManga
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

/**
 * Finds and deletes downloads that are no longer needed, after Komikku's download clean-up (from TachiyomiSY).
 * Only folders of installed sources are looked at. [find] deletes nothing: the caller shows the count and only
 * then calls [delete]. Manga and novels share one download tree, anime has its own.
 */
@Inject
class DownloadCleaner(
    private val context: Context,
    private val mangaHandler: MangaDatabaseHandler,
    private val animeHandler: AnimeDatabaseHandler,
    private val mangaSourceManager: MangaSourceManager,
    private val animeSourceManager: AnimeSourceManager,
    private val mangaProvider: MangaDownloadProvider,
    private val animeProvider: AnimeDownloadProvider,
    private val mangaDownloadManager: MangaDownloadManager,
    private val animeDownloadManager: AnimeDownloadManager,
    private val mangaCache: MangaDownloadCache,
    private val animeCache: AnimeDownloadCache,
    private val getChapters: GetChaptersByMangaId,
    private val getEpisodes: GetEpisodesByAnimeId,
    private val getMangaCategories: GetMangaCategories,
    private val getAnimeCategories: GetAnimeCategories,
    private val preferences: DownloadPreferences,
) {

    /** A queued download has a half-written folder that would look orphaned. */
    fun isQueueBusy(): Boolean =
        mangaDownloadManager.queueState.value.isNotEmpty() || animeDownloadManager.queueState.value.isNotEmpty()

    suspend fun find(removeRead: Boolean, removeNotInLibrary: Boolean): List<UniFile> = withIOContext {
        findManga(removeRead, removeNotInLibrary) + findAnime(removeRead, removeNotInLibrary)
    }

    /** @return how many were deleted. */
    suspend fun delete(files: List<UniFile>): Int = withIOContext {
        if (isQueueBusy()) return@withIOContext 0
        val deleted = files.count { it.delete() }
        mangaCache.invalidateCache()
        animeCache.invalidateCache()
        deleted
    }

    private suspend fun findManga(removeRead: Boolean, removeNotInLibrary: Boolean): List<UniFile> {
        val all = mangaHandler.awaitList { mangaQueries.getAllManga(::mapManga) }
        // Merged into a library entry counts as being in the library
        val kept = all.filter { it.favorite }.map { it.id }.toMutableSet()
        kept.addAll(
            MergedEntryStore.all(context)
                .filterKeys { it.startsWith("manga:") && it.substringAfter(':').toLong() in kept }
                .values.flatten(),
        )
        val excluded = preferences.removeExcludeCategories.get().map { it.toLong() }.toSet()
        val withBookmarks = preferences.removeBookmarkedChapters.get()

        val bySourceDir = all.groupBy { mangaProvider.getSourceDirName(mangaSourceManager.getOrStub(it.source)) }
        return mangaSourceManager.getCatalogueSources()
            .map { mangaProvider.getSourceDirName(it) to it }
            .distinctBy { it.first }
            .flatMap { (dirName, source) ->
                val entries = bySourceDir[dirName].orEmpty().map { manga ->
                    CleanupEntry(titleDirNames(manga.title, manga.ogTitle), manga.id in kept) {
                        runBlocking {
                            val protected = getMangaCategories.await(manga.id)
                                .map { it.id }.ifEmpty { listOf(0L) }.any { it in excluded }
                            getChapters.await(manga.id).map {
                                CleanupItem(
                                    mangaProvider.getValidChapterDirNames(it.name, it.scanlator, it.url),
                                    it.read && !protected && (withBookmarks || !it.bookmark),
                                )
                            }
                        }
                    }
                }
                plan(mangaProvider.findSourceDir(source), entries, removeRead, removeNotInLibrary)
            }
    }

    private suspend fun findAnime(removeRead: Boolean, removeNotInLibrary: Boolean): List<UniFile> {
        val all = animeHandler.awaitList { animesQueries.getAllAnime(::mapAnime) }
        val favorites = all.filter { it.favorite }.map { it.id }.toSet()
        // A season of a library anime, or one merged into it, counts as being in the library
        val kept = (favorites + all.filter { it.parentId in favorites }.map { it.id }).toMutableSet()
        kept.addAll(
            MergedEntryStore.all(context)
                .filterKeys { it.startsWith("anime:") && it.substringAfter(':').toLong() in kept }
                .values.flatten(),
        )
        val excluded = preferences.removeExcludeAnimeCategories.get().map { it.toLong() }.toSet()
        val withBookmarks = preferences.removeBookmarkedChapters.get()

        val bySourceDir = all.groupBy { animeProvider.getSourceDirName(animeSourceManager.getOrStub(it.source)) }
        return animeSourceManager.getCatalogueSources()
            .map { animeProvider.getSourceDirName(it) to it }
            .distinctBy { it.first }
            .flatMap { (dirName, source) ->
                val entries = bySourceDir[dirName].orEmpty().map { anime ->
                    CleanupEntry(titleDirNames(anime.title, anime.ogTitle), anime.id in kept) {
                        runBlocking {
                            val protected = getAnimeCategories.await(anime.id)
                                .map { it.id }.ifEmpty { listOf(0L) }.any { it in excluded }
                            getEpisodes.await(anime.id).map {
                                CleanupItem(
                                    animeProvider.getValidEpisodeDirNames(it.name, it.scanlator, it.url),
                                    it.seen && !protected && (withBookmarks || !it.bookmark),
                                )
                            }
                        }
                    }
                }
                plan(animeProvider.findSourceDir(source), entries, removeRead, removeNotInLibrary)
            }
    }

    // Both settings of "disallow non-ASCII filenames", which may have changed since the download
    private fun titleDirNames(vararg titles: String): List<String> = titles.flatMap {
        listOf(
            DiskUtil.buildValidFilename(it, disallowNonAscii = false),
            DiskUtil.buildValidFilename(it, disallowNonAscii = true),
        )
    }

    private fun plan(
        sourceDir: UniFile?,
        entries: List<CleanupEntry>,
        removeRead: Boolean,
        removeNotInLibrary: Boolean,
    ): List<UniFile> = planCleanup(
        titleFolders = sourceDir?.listFiles().orEmpty().filter { it.isDirectory },
        entries = entries,
        name = { it.name.orEmpty() },
        children = { it.listFiles().orEmpty().toList() },
        // Leave loose files (covers, .nomedia, externally saved videos) alone
        isDownload = { it.isDirectory || it.extension.equals("cbz", ignoreCase = true) },
        removeRead = removeRead,
        removeNotInLibrary = removeNotInLibrary,
    )
}
