package eu.kanade.tachiyomi.ui.browse.feed

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import kotlinx.coroutines.flow.first
import tachiyomi.domain.source.anime.interactor.GetFeedSavedSearchGlobal
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

/** The limit of the Feed tab, for screens that add to it without having its items loaded. */
@Inject
class GlobalFeedLimit(
    private val getFeedSavedSearchGlobal: GetFeedSavedSearchGlobal,
    private val sourceManager: AnimeSourceManager,
    private val mangaSourceManager: MangaSourceManager,
) {

    /** Whether the Feed chip that [sourceId] belongs to has no room left. */
    suspend fun isFull(sourceId: Long): Boolean {
        sourceManager.isInitialized.first { it }
        val media = mediaOf(sourceId)
        return isFeedFull(getFeedSavedSearchGlobal.await().count { mediaOf(it.source) == media })
    }

    private suspend fun mediaOf(sourceId: Long): BrowseMedia {
        val animeInstalled = sourceManager.get(sourceId) != null
        val mangaSource = if (animeInstalled) null else mangaSourceManager.get(sourceId) as? CatalogueSource
        val missing = !animeInstalled && mangaSource == null
        return feedMediaOf(
            sourceId = sourceId,
            animeInstalled = animeInstalled,
            mangaInstalled = mangaSource != null,
            novelInstalled = mangaSource is NovelSource,
            animeRemembered = missing && sourceManager.getOrStub(sourceId).name.isNotBlank(),
            mangaRemembered = missing && mangaSourceManager.getOrStub(sourceId).name.isNotBlank(),
        )
    }
}
