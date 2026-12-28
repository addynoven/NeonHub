package eu.kanade.tachiyomi.ui.download.manga

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.ui.ModePreferences
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.filterRead
import eu.kanade.domain.ui.model.matches
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.download.DownloadQueueEntry
import eu.kanade.tachiyomi.ui.download.DownloadQueueSection
import eu.kanade.tachiyomi.ui.download.mergeShownOrder
import eu.kanade.tachiyomi.ui.download.moveToEdge
import eu.kanade.tachiyomi.ui.download.reconcileQueueOrder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MangaDownloadQueueViewModel(
    private val downloadManager: MangaDownloadManager,
    modePreferences: ModePreferences,
) : ViewModel() {

    // With one kind switched off there is no switch to bring its downloads back, so everything shows
    private val readFilter = combine(modePreferences.visibilityFlow(), modePreferences.readFilter.changes()) {
            visibility, stored ->
        if (visibility.readSubTabs.size > 1) stored else ReadSubTab.ALL
    }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            modePreferences.readFilter.get().takeIf { modePreferences.visibility().readSubTabs.size > 1 }
                ?: ReadSubTab.ALL,
        )
    val composeState: StateFlow<List<DownloadQueueSection>> = downloadManager.queueState
        .map { downloads ->
            downloads.groupBy { it.source }.map { (source, entries) ->
                DownloadQueueSection(source.id, source.name, entries.map(DownloadQueueEntry::Manga))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())

    /** The part of [composeState] under the Manga or Novels choice. A section holds one source, so one kind. */
    val shownState: StateFlow<List<DownloadQueueSection>> = combine(composeState, readFilter) { sections, filter ->
        sections.filterRead(filter) { it.id }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())

    val isDownloaderRunning = downloadManager.isDownloaderRunning
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), false)

    fun startDownloads() = downloadManager.startDownloads()

    fun pauseDownloads() = downloadManager.pauseDownloads()

    /** Cancels what the Manga or Novels choice shows. */
    fun clearQueue() {
        val filter = readFilter.value
        if (filter == ReadSubTab.ALL) {
            downloadManager.clearQueue()
        } else {
            cancel(downloadManager.queueState.value.filter { filter.matches(it.source.id) })
        }
    }

    fun reorder(downloads: List<MangaDownload>) {
        val current = downloadManager.queueState.value
        val requested = reconcileQueueOrder(downloads, current) { it.chapter.id }
        val filter = readFilter.value
        val reordered = if (filter == ReadSubTab.ALL) {
            requested
        } else {
            // A list that only holds one kind must not push that kind ahead of the other
            val shown = downloads.map { it.chapter.id }.toSet()
            mergeShownOrder(requested.filter { it.chapter.id in shown }, current) { it.chapter.id in shown }
        }
        if (reordered != current) downloadManager.reorderQueue(reordered)
    }

    fun cancel(downloads: List<MangaDownload>) = downloadManager.cancelQueuedDownloads(downloads)

    fun move(download: MangaDownload, toTop: Boolean) {
        val sections = composeState.value.map { section ->
            section.downloads.map { (it as DownloadQueueEntry.Manga).download }
        }
        reorder(moveToEdge(sections, download, toTop))
    }

    fun moveSeries(download: MangaDownload, toTop: Boolean) {
        val (selected, others) = composeState.value.flatMap { section ->
            section.downloads.map { (it as DownloadQueueEntry.Manga).download }
        }.partition { it.manga.id == download.manga.id }
        reorder(if (toTop) selected + others else others + selected)
    }

    fun cancelSeries(download: MangaDownload) {
        cancel(downloadManager.queueState.value.filter { it.manga.id == download.manga.id })
    }

    fun <R : Comparable<R>> reorderComposeQueue(selector: (MangaDownload) -> R, reverse: Boolean = false) {
        reorder(
            composeState.value.flatMap { section ->
                section.downloads.map { (it as DownloadQueueEntry.Manga).download }
                    .sortedBy(selector).let { if (reverse) it.reversed() else it }
            },
        )
    }
}
