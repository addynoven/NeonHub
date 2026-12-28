package eu.kanade.tachiyomi.data.library

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadProvider
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadProvider
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.repository.ChapterRepository
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.repository.EpisodeRepository
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

// KMK -->
/** Komikku's "Clear entry" and "Open folder", for an entry and the sources merged into it. */
@Inject
class EntryTools(
    private val context: Context,
    private val getManga: GetManga,
    private val getAnime: GetAnime,
    private val mangaSourceManager: MangaSourceManager,
    private val animeSourceManager: AnimeSourceManager,
    private val mangaDownloadManager: MangaDownloadManager,
    private val animeDownloadManager: AnimeDownloadManager,
    private val mangaDownloadProvider: MangaDownloadProvider,
    private val animeDownloadProvider: AnimeDownloadProvider,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val chapterRepository: ChapterRepository,
    private val episodeRepository: EpisodeRepository,
) {

    /** Deleting the chapters or episodes also deletes their history, the database cascades it. */
    suspend fun clear(entryId: Long, isManga: Boolean, downloads: Boolean, items: Boolean) {
        val ids = listOf(entryId) + MergedEntryStore.getMergedIds(context, isManga, entryId)
        ids.forEach { id ->
            if (isManga) {
                val manga = getManga.await(id) ?: return@forEach
                if (downloads) {
                    mangaDownloadManager.deleteManga(manga, mangaSourceManager.getOrStub(manga.source))
                }
                if (items) {
                    chapterRepository.removeChaptersWithIds(getChaptersByMangaId.await(id).map { it.id })
                }
            } else {
                val anime = getAnime.await(id) ?: return@forEach
                if (downloads) {
                    animeDownloadManager.deleteAnime(anime, animeSourceManager.getOrStub(anime.source))
                }
                if (items) {
                    episodeRepository.removeEpisodesWithIds(getEpisodesByAnimeId.await(id).map { it.id })
                }
            }
        }
        MergedSourceSettings.notifyRefreshed()
    }

    /** False when there is no download folder to open, or no app that can show it. */
    suspend fun openFolder(entryId: Long, isManga: Boolean): Boolean {
        val dir: UniFile? = if (isManga) {
            getManga.await(entryId)?.let {
                mangaDownloadProvider.findMangaDir(it.title, mangaSourceManager.getOrStub(it.source))
            }
        } else {
            getAnime.await(entryId)?.let {
                animeDownloadProvider.findAnimeDir(it.title, animeSourceManager.getOrStub(it.source))
            }
        }
        if (dir == null) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dir.uri, DocumentsContract.Document.MIME_TYPE_DIR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to open the folder" }
            false
        }
    }
}
// KMK <--
