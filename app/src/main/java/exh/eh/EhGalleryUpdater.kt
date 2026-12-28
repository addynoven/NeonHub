package exh.eh

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import eu.kanade.tachiyomi.network.HttpException
import exh.favorites.EhFavoritesStore
import exh.favorites.GalleryCheck
import exh.favorites.GalleryId
import exh.gallery.EhGalleryImporter
import exh.gallery.EhGalleryParser
import exh.gallery.EhGalleryVersion
import exh.source.EHentaiSource
import tachiyomi.domain.entries.manga.interactor.SetCustomMangaInfo
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Duration.Companion.days

sealed interface EhUpdateOutcome {
    data object UpToDate : EhUpdateOutcome
    data class Moved(val manga: Manga, val chapter: Chapter, val oldDownloadsKept: Boolean) : EhUpdateOutcome

    /** A newer version exists but the entry was left as it is. */
    data class Held(val manga: Manga, val reason: Reason) : EhUpdateOutcome

    enum class Reason { DOWNLOADED, MERGED }
}

/** Checks one library gallery for a newer version and moves the entry to it. */
@Inject
class EhGalleryUpdater(
    private val context: Context,
    private val importer: EhGalleryImporter,
    private val mover: EhGalleryMover,
    private val store: EhFavoritesStore,
    private val downloadManager: MangaDownloadManager,
    private val coverCache: MangaCoverCache,
    private val customMangaRepository: CustomMangaRepository,
    private val setCustomMangaInfo: SetCustomMangaInfo,
    private val getChaptersByMangaId: GetChaptersByMangaId,
) {
    suspend fun check(manga: Manga, source: EHentaiSource, throttle: suspend () -> Unit): EhUpdateOutcome {
        val now = System.currentTimeMillis()
        throttle()
        val old = try {
            EhGalleryParser.parseVersion(source.getDocument(source.baseUrl + manga.url))
        } catch (e: HttpException) {
            if (e.code != 404) throw e
            // The gallery is gone: stop asking
            store.setGalleryCheck(manga.id, GalleryCheck(now, aged = true))
            return EhUpdateOutcome.UpToDate
        }
        val newerUrl = old.newerUrl?.takeIf { it != manga.url }
        if (newerUrl == null) {
            store.setGalleryCheck(manga.id, GalleryCheck(now, aged = isAged(old, now)))
            return EhUpdateOutcome.UpToDate
        }

        val oldId = GalleryId.fromUrl(manga.url) ?: return EhUpdateOutcome.UpToDate
        val newId = GalleryId.fromUrl(newerUrl) ?: return EhUpdateOutcome.UpToDate
        store.setGalleryCheck(manga.id, GalleryCheck(now, aged = false))
        val merged = MergedEntryStore.all(context).any { (key, ids) ->
            key == MergedEntryStore.key(true, manga.id) || (key.startsWith("manga:") && manga.id in ids)
        }
        if (merged) return EhUpdateOutcome.Held(manga, EhUpdateOutcome.Reason.MERGED)

        throttle()
        val newPages = EhGalleryParser.parseVersion(source.getDocument(source.baseUrl + newerUrl)).pages
        throttle()
        val newer = importer.store(source, newerUrl)
        val chapter = getChaptersByMangaId.await(newer.id).singleOrNull()
            ?: error("The new version has no chapter")

        // Looked for on disk: the download cache may still be loading
        val oldDownloads = getChaptersByMangaId.await(manga.id).any { isOnDisk(it, manga.title, source) }
        // Downloads are filed by title and chapter name, which the two versions can share. The new entry would
        // then show the old pages as its own, so the user decides first. Custom info moves with the entry, so
        // a custom title is the one the new entry will be filed under.
        val newTitle = customMangaRepository.get(manga.id)?.title ?: newer.title
        if (oldDownloads && isOnDisk(chapter, newTitle, source)) {
            return EhUpdateOutcome.Held(manga, EhUpdateOutcome.Reason.DOWNLOADED)
        }

        moveWithCustomInfo(manga, newer) {
            mover.move(
                oldMangaId = manga.id,
                newMangaId = newer.id,
                oldGallery = oldId,
                newGallery = newId,
                carryRead = newPages != null && old.pages != null && newPages <= old.pages,
            )
        }
        return EhUpdateOutcome.Moved(newer, chapter, oldDownloads)
    }

    private fun isOnDisk(chapter: Chapter, title: String, source: EHentaiSource) =
        downloadManager.isChapterDownloadedOnDisk(chapter.name, chapter.scanlator, chapter.url, title, source)

    /**
     * Custom info and covers are files, outside the database transaction: they are copied first and taken back
     * if the move fails, and the old ones are only removed once it has succeeded.
     */
    private suspend fun moveWithCustomInfo(old: Manga, new: Manga, move: suspend () -> Unit) {
        val info = customMangaRepository.get(old.id)
        val before = customMangaRepository.get(new.id)
        if (info != null && before == null) setCustomMangaInfo.set(info.copy(id = new.id))
        try {
            if (old.hasCustomCover(coverCache) && !new.hasCustomCover(coverCache)) {
                coverCache.getCustomCoverFile(old.id).inputStream().use { coverCache.setCustomCoverToCache(new, it) }
            }
            move()
        } catch (e: Throwable) {
            if (info != null && before == null) setCustomMangaInfo.set(CustomMangaInfo(id = new.id, title = null))
            throw e
        }
        if (info != null) setCustomMangaInfo.set(CustomMangaInfo(id = old.id, title = null))
    }

    /** Komikku stops checking galleries posted over a year ago. */
    private fun isAged(version: EhGalleryVersion, now: Long): Boolean {
        val posted = version.posted ?: return false
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val time = runCatching { format.parse(posted)?.time }.getOrNull() ?: return false
        return now - time > 365.days.inWholeMilliseconds
    }
}
