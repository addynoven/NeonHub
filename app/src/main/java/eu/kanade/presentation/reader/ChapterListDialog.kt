package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.entries.manga.components.MangaChapterListItem
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.reader.chapter.ReaderChapterItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The reader's chapter list, adapted from Komikku's ChapterListDialog.
 */
@Composable
fun ChapterListDialog(
    onDismissRequest: () -> Unit,
    chapters: ImmutableList<ReaderChapterItem>,
    onClickChapter: (Chapter) -> Unit,
    onBookmark: (Chapter) -> Unit,
    // KMK -->
    downloadQueue: StateFlow<List<MangaDownload>>,
    downloadProgress: () -> Flow<MangaDownload>,
    isDownloaded: (ReaderChapterItem) -> Boolean,
    onDownloadAction: (Chapter, ChapterDownloadAction) -> Unit,
    // KMK <--
) {
    val state = rememberLazyListState(chapters.indexOfFirst { it.isCurrent }.coerceAtLeast(0))
    val downloadQueueState by downloadQueue.collectAsState()
    var deletedIds by remember { mutableStateOf(emptySet<Long>()) }
    var chapterToDelete by remember { mutableStateOf<Chapter?>(null) }

    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
    ) {
        LazyColumn(
            state = state,
            modifier = Modifier.heightIn(min = 200.dp, max = 500.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
        ) {
            items(
                items = chapters,
                key = { "chapter-list-${it.chapter.id}" },
            ) { chapterItem ->
                val chapterId = chapterItem.chapter.id
                val activeDownload = downloadQueueState.find { it.chapter.id == chapterId }
                val progress = if (activeDownload != null) {
                    remember(chapterId) {
                        downloadProgress()
                            .filter { it.chapter.id == chapterId }
                            .map { it.progress }
                    }.collectAsState(0).value
                } else {
                    0
                }
                val downloadState = when {
                    activeDownload != null -> activeDownload.status
                    chapterId !in deletedIds && isDownloaded(chapterItem) -> MangaDownload.State.DOWNLOADED
                    else -> MangaDownload.State.NOT_DOWNLOADED
                }
                MangaChapterListItem(
                    title = chapterItem.chapter.name,
                    date = chapterItem.chapter.dateUpload
                        .takeIf { it > 0L }
                        ?.let { relativeDateText(it) },
                    readProgress = null,
                    scanlator = chapterItem.chapter.scanlator,
                    read = chapterItem.chapter.read,
                    bookmark = chapterItem.chapter.bookmark,
                    // Marks the chapter being read
                    selected = chapterItem.isCurrent,
                    // KMK -->
                    downloadIndicatorEnabled = true,
                    // KMK <--
                    downloadStateProvider = { downloadState },
                    downloadProgressProvider = { progress },
                    chapterSwipeStartAction = LibraryPreferences.ChapterSwipeAction.ToggleBookmark,
                    chapterSwipeEndAction = LibraryPreferences.ChapterSwipeAction.ToggleBookmark,
                    onLongClick = {},
                    onClick = { onClickChapter(chapterItem.chapter) },
                    // KMK -->
                    onDownloadClick = { action ->
                        if (action == ChapterDownloadAction.DELETE) {
                            chapterToDelete = chapterItem.chapter
                        } else {
                            deletedIds = deletedIds - chapterItem.chapter.id
                            onDownloadAction(chapterItem.chapter, action)
                        }
                    },
                    // KMK <--
                    onChapterSwipe = { onBookmark(chapterItem.chapter) },
                )
            }
        }
    }

    chapterToDelete?.let { chapter ->
        AlertDialog(
            onDismissRequest = { chapterToDelete = null },
            text = { Text(stringResource(TLMR.strings.reader_confirm_delete_download)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletedIds = deletedIds + chapter.id
                        onDownloadAction(chapter, ChapterDownloadAction.DELETE)
                        chapterToDelete = null
                    },
                ) {
                    Text(stringResource(MR.strings.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { chapterToDelete = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}
