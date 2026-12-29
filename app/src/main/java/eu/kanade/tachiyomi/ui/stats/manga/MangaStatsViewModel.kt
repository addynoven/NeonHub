package eu.kanade.tachiyomi.ui.stats.manga

import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMapNotNull
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.util.fastCountNot
import eu.kanade.core.util.fastFilterNot
import eu.kanade.domain.ui.ModePreferences
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.filterRead
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.presentation.more.stats.data.StatsData
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.stats.nonLibraryManga
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.history.manga.interactor.GetTotalReadDuration
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_VIEWED
import tachiyomi.domain.library.service.TrackerCompletion
import tachiyomi.domain.library.service.completedMangaIds
import tachiyomi.domain.library.service.isFinishedOnTracker
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.source.local.entries.manga.isLocal

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MangaStatsViewModel(
    private val downloadManager: MangaDownloadManager,
    private val getLibraryManga: GetLibraryManga,
    private val getTotalReadDuration: GetTotalReadDuration,
    private val getTracks: GetMangaTracks,
    private val preferences: LibraryPreferences,
    private val trackerCompletion: TrackerCompletion,
    private val trackerManager: TrackerManager,
    // SY -->
    private val mangaRepository: MangaRepository,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    // SY <--
    private val getHistory: GetMangaHistory,
    private val modePreferences: ModePreferences,
) : ViewModel() {

    val state: StateFlow<StatsScreenState>
        field = MutableStateFlow<StatsScreenState>(StatsScreenState.Loading)

    private val loggedInTrackers by lazy { trackerManager.loggedInTrackers().filter { it is MangaTracker } }

    // SY -->
    val includesRead: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun toggleIncludeRead() {
        includesRead.update { !it }
    }
    // SY <--

    init {
        viewModelScope.launchIO {
            combine(includesRead, modePreferences.readFilterFlow(), ::Pair)
                .collectLatest { (includeRead, filter) -> load(includeRead, filter) }
        }
    }

    private suspend fun load(includeRead: Boolean, filter: ReadSubTab) {
        state.update { StatsScreenState.Loading }

        // SY -->
        val library = getLibraryManga.await().filterRead(filter) { it.manga.source }
        val libraryManga = library + if (includeRead) {
            mangaRepository.getReadMangaNotInLibrary()
                .filterRead(filter) { it.source }
                .map { nonLibraryManga(it, getChaptersByMangaId.await(it.id)) }
        } else {
            emptyList()
        }
        // SY <--

        val distinctLibraryManga = libraryManga.fastDistinctBy { it.id }

        val mangaTrackMap = getMangaTrackMap(distinctLibraryManga)
        val scoredMangaTrackerMap = getScoredMangaTrackMap(mangaTrackMap)

        val meanScore = getTrackMeanScore(scoredMangaTrackerMap)

        val overviewStatData = StatsData.MangaOverview(
            libraryMangaCount = distinctLibraryManga.size,
            completedMangaCount = distinctLibraryManga.count {
                it.manga.status.toInt() == SManga.COMPLETED && it.unreadCount == 0L
            },
            totalReadDuration = readDuration(filter),
        )

        val titlesStatData = StatsData.MangaTitles(
            globalUpdateItemCount = getGlobalUpdateItemCount(
                library,
                trackerCompletion.completedMangaIds(getTracks.await()),
            ),
            startedMangaCount = distinctLibraryManga.count { it.hasStarted },
            localMangaCount = distinctLibraryManga.count { it.manga.isLocal() },
        )

        val chaptersStatData = StatsData.Chapters(
            totalChapterCount = distinctLibraryManga.sumOf { it.totalChapters }.toInt(),
            readChapterCount = distinctLibraryManga.sumOf { it.readCount }.toInt(),
            downloadCount = if (filter == ReadSubTab.ALL) {
                downloadManager.getDownloadCount()
            } else {
                distinctLibraryManga.sumOf { downloadManager.getDownloadCount(it.manga) }
            },
        )

        val trackersStatData = StatsData.Trackers(
            trackedTitleCount = mangaTrackMap.count { it.value.isNotEmpty() },
            meanScore = meanScore,
            trackerCount = loggedInTrackers.size,
        )

        state.update {
            StatsScreenState.SuccessManga(
                overview = overviewStatData,
                titles = titlesStatData,
                chapters = chaptersStatData,
                trackers = trackersStatData,
            )
        }
    }

    /** The total counts every title read, in the library or not, so one kind is summed over its own history. */
    private suspend fun readDuration(filter: ReadSubTab): Long {
        if (filter == ReadSubTab.ALL) return getTotalReadDuration.await()
        return getHistory.subscribeEntries("").first()
            .filterRead(filter) { it.coverData.sourceId }
            .map { it.mangaId }
            .distinct()
            .sumOf { mangaId -> getHistory.await(mangaId).sumOf { it.readDuration } }
    }

    private fun getGlobalUpdateItemCount(
        libraryManga: List<LibraryManga>,
        completedOnTracker: Set<Long>,
    ): Int {
        val includedCategories = preferences.updateCategories.get().map { it.toLong() }
        val includedManga = if (includedCategories.isNotEmpty()) {
            libraryManga.filter { it.category in includedCategories }
        } else {
            libraryManga
        }

        val excludedCategories = preferences.updateCategoriesExclude.get().map { it.toLong() }
        val excludedMangaIds = if (excludedCategories.isNotEmpty()) {
            libraryManga.fastMapNotNull { manga ->
                manga.id.takeIf { manga.category in excludedCategories }
            }
        } else {
            emptyList()
        }

        val updateRestrictions = preferences.autoUpdateMangaRestrictions.get()
        return includedManga
            .fastFilterNot { it.manga.id in excludedMangaIds }
            .fastDistinctBy { it.manga.id }
            .fastFilterNot {
                (ENTRY_NON_COMPLETED in updateRestrictions && it.manga.status.toInt() == SManga.COMPLETED) ||
                    isFinishedOnTracker(
                        updateRestrictions,
                        it.manga.id in completedOnTracker,
                        it.unreadCount,
                        it.totalChapters,
                    ) ||
                    (ENTRY_HAS_UNVIEWED in updateRestrictions && it.unreadCount != 0L) ||
                    (ENTRY_NON_VIEWED in updateRestrictions && it.totalChapters > 0 && !it.hasStarted)
            }.size
    }

    private suspend fun getMangaTrackMap(libraryManga: List<LibraryManga>): Map<Long, List<MangaTrack>> {
        val loggedInTrackerIds = loggedInTrackers.map { it.id }.toHashSet()
        return libraryManga.associate { manga ->
            val tracks = getTracks.await(manga.id)
                .fastFilter { it.trackerId in loggedInTrackerIds }

            manga.id to tracks
        }
    }

    private fun getScoredMangaTrackMap(mangaTrackMap: Map<Long, List<MangaTrack>>): Map<Long, List<MangaTrack>> {
        return mangaTrackMap.mapNotNull { (mangaId, tracks) ->
            val trackList = tracks.mapNotNull { track ->
                track.takeIf { track.score > 0.0 }
            }
            if (trackList.isEmpty()) return@mapNotNull null
            mangaId to trackList
        }.toMap()
    }

    private fun getTrackMeanScore(scoredMangaTrackMap: Map<Long, List<MangaTrack>>): Double {
        return scoredMangaTrackMap
            .map { (_, tracks) ->
                tracks.map(::get10PointScore).average()
            }
            .fastFilter { !it.isNaN() }
            .average()
    }

    private fun get10PointScore(track: MangaTrack): Double {
        val service = trackerManager.get(track.trackerId)!!
        return service.mangaService.get10PointScore(track)
    }
}
