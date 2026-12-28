package eu.kanade.tachiyomi.ui.recents

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.history.inPlaybackOrder
import eu.kanade.domain.recents.RecentsItem
import eu.kanade.domain.recents.partitionAnime
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.components.EntryBottomActionMenu
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryViewModel
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryViewModel
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesViewModel
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesViewModel
import mihon.app.di.appGraph

/** The actions on selected updates, each sent to the side its item belongs to. */
@Composable
fun RecentsUpdatesSelectionBar(
    selected: List<RecentsItem<RecentsValue>>,
    anime: RecentsAnimeActions,
    onDone: () -> Unit,
    onDelete: (List<RecentsValue>) -> Unit,
) {
    val context = LocalContext.current
    val external = remember { context.appGraph.playerPreferences }.alwaysUseExternalPlayer().get()
    val animeViewModel = metroViewModel<AnimeUpdatesViewModel>()
    val mangaViewModel = metroViewModel<MangaUpdatesViewModel>()

    val values = selected.map { it.value }
    val animeItems = values.filterIsInstance<RecentsValue.AnimeUpdate>().map { it.item }
    val mangaItems = values.filterIsInstance<RecentsValue.MangaUpdate>().map { it.item }
    val bookmarks = animeItems.map { it.update.bookmark } + mangaItems.map { it.update.bookmark }
    val started = animeItems.any { it.update.seen || it.update.lastSecondSeen > 0L } ||
        mangaItems.any { it.update.read || it.update.lastPageRead > 0L }
    val animeOnly = animeItems.isNotEmpty() && mangaItems.isEmpty()

    fun bookmark(bookmark: Boolean) {
        animeViewModel.bookmarkUpdates(animeItems, bookmark)
        mangaViewModel.bookmarkUpdates(mangaItems, bookmark)
        onDone()
    }
    fun fillermark(fillermark: Boolean) {
        animeViewModel.fillermarkUpdates(animeItems, fillermark)
        onDone()
    }
    fun markRead(read: Boolean) {
        animeViewModel.markUpdatesSeen(animeItems, read)
        mangaViewModel.markUpdatesRead(mangaItems, read)
        onDone()
    }

    EntryBottomActionMenu(
        visible = selected.isNotEmpty(),
        isManga = animeItems.isEmpty(),
        modifier = Modifier.fillMaxWidth(),
        onBookmarkClicked = { bookmark(true) }.takeIf { bookmarks.any { !it } },
        onRemoveBookmarkClicked = { bookmark(false) }.takeIf { bookmarks.isNotEmpty() && bookmarks.all { it } },
        onFillermarkClicked = { fillermark(true) }
            .takeIf { animeOnly && animeItems.any { !it.update.fillermark } },
        onRemoveFillermarkClicked = { fillermark(false) }
            .takeIf { animeOnly && animeItems.all { it.update.fillermark } },
        onMarkAsViewedClicked = { markRead(true) }.takeIf { values.any { it.unread } },
        onMarkAsUnviewedClicked = { markRead(false) }.takeIf { started },
        onDownloadClicked = {
            val missing = values.filterNot { it.isDownloaded }
            animeViewModel.downloadEpisodes(
                missing.filterIsInstance<RecentsValue.AnimeUpdate>().map { it.item },
                EpisodeDownloadAction.START,
            )
            mangaViewModel.downloadChapters(
                missing.filterIsInstance<RecentsValue.MangaUpdate>().map { it.item },
                ChapterDownloadAction.START,
            )
            onDone()
        }.takeIf { values.any { !it.isDownloaded } },
        onDeleteClicked = { onDelete(values.filter { it.isDownloaded }) }
            .takeIf { values.any { it.isDownloaded } },
        onExternalClicked = { anime.openUpdate(animeItems.single(), true) }
            .takeIf { !external && animeOnly && animeItems.size == 1 },
        onInternalClicked = { anime.openUpdate(animeItems.single(), true) }
            .takeIf { external && animeOnly && animeItems.size == 1 },
        onCastClicked = anime.castUpdates?.takeIf { animeOnly }?.let { cast ->
            {
                cast(animeItems)
                onDone()
            }
        },
    )
}

/** The actions on selected history entries, each sent to the side its entry belongs to. */
@Composable
fun RecentsHistorySelectionBar(
    selected: List<RecentsItem<RecentsValue>>,
    anime: RecentsAnimeActions,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val external = remember { context.appGraph.playerPreferences }.alwaysUseExternalPlayer().get()
    val animeViewModel = metroViewModel<AnimeHistoryViewModel>()
    val mangaViewModel = metroViewModel<MangaHistoryViewModel>()

    fun List<RecentsItem<RecentsValue>>.entries() = mapNotNull { (it.value as? RecentsValue.History)?.entry }
    val (animeItems, readItems) = selected.partitionAnime()
    val animeEntries = animeItems.entries()
    val readEntries = readItems.entries()
    val animeOnly = animeEntries.isNotEmpty() && readEntries.isEmpty()
    // The default player opens what is tapped, so "play selected" goes to that one
    val play = {
        anime.play(animeEntries.inPlaybackOrder())
        onDone()
    }

    EntryBottomActionMenu(
        visible = selected.isNotEmpty(),
        isManga = animeEntries.isEmpty(),
        modifier = Modifier.fillMaxWidth(),
        onMarkAsViewedClicked = {
            animeEntries.filterNot { it.isSeen }.groupBy { it.titleId }.forEach { (titleId, ofTitle) ->
                animeViewModel.markEpisodesSeen(titleId, ofTitle.map { it.itemId }.distinct())
            }
            val chapters = readEntries.filterNot { it.isSeen }.map { it.itemId }.distinct()
            if (chapters.isNotEmpty()) mangaViewModel.markChaptersRead(chapters)
            onDone()
        }.takeIf { (animeEntries + readEntries).any { !it.isSeen } },
        onDeleteClicked = {
            animeViewModel.removeFromHistory(animeEntries.map { it.historyId })
            mangaViewModel.removeFromHistory(readEntries.map { it.historyId })
            onDone()
        },
        onExternalClicked = play.takeIf { animeOnly && external },
        onInternalClicked = play.takeIf { animeOnly && !external },
        onCastClicked = anime.castHistory?.takeIf { animeOnly }?.let { cast ->
            {
                cast(animeEntries.inPlaybackOrder())
                onDone()
            }
        },
    )
}
