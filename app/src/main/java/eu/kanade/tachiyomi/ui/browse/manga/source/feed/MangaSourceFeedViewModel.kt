package eu.kanade.tachiyomi.ui.browse.manga.source.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.source.manga.interactor.GetMangaIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.manga.MangaSourceFeedUI
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.ui.browse.feed.isFeedFull
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.MangaFilterSerializer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.interactor.CountFeedSavedSearchBySourceId
import tachiyomi.domain.source.anime.interactor.DeleteFeedSavedSearchById
import tachiyomi.domain.source.anime.interactor.GetFeedSavedSearchBySourceId
import tachiyomi.domain.source.anime.interactor.GetSavedSearchBySourceId
import tachiyomi.domain.source.anime.interactor.InsertFeedSavedSearch
import tachiyomi.domain.source.anime.interactor.ReorderFeed
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.FeedSavedSearchUpdate
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.domain.source.manga.service.MangaSourceManager

/**
 * The page of one manga or novel source: Latest, Popular and the saved searches added to it, each as a row.
 * Adapted from Komikku's SourceFeedScreenModel.
 */
@AssistedInject
class MangaSourceFeedViewModel(
    @Assisted private val sourceId: Long,
    uiPreferences: UiPreferences,
    private val sourceManager: MangaSourceManager,
    private val sourcePreferences: SourcePreferences,
    private val getIncognitoState: GetMangaIncognitoState,
    private val getManga: GetManga,
    private val networkToLocalManga: NetworkToLocalManga,
    private val getFeedSavedSearchBySourceId: GetFeedSavedSearchBySourceId,
    private val getSavedSearchBySourceId: GetSavedSearchBySourceId,
    private val countFeedSavedSearchBySourceId: CountFeedSavedSearchBySourceId,
    private val insertFeedSavedSearch: InsertFeedSavedSearch,
    private val deleteFeedSavedSearchById: DeleteFeedSavedSearchById,
    private val reorderFeed: ReorderFeed,
) : ViewModel() {

    private val mutableState = MutableStateFlow(MangaSourceFeedState())
    val state: StateFlow<MangaSourceFeedState> = mutableState.asStateFlow()

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sourceId: Long): MangaSourceFeedViewModel
    }

    val startExpanded by uiPreferences.expandFilters.asState(viewModelScope)

    private val dispatcher = Dispatchers.IO.limitedParallelism(5)
    private val orderMutex = Mutex()
    private var feedJob: Job? = null

    private val catalogueSource get() = state.value.source as? CatalogueSource

    init {
        viewModelScope.launchIO {
            val source = sourceManager.getOrStub(sourceId)
            mutableState.update { it.copy(source = source) }
            if (source !is CatalogueSource) return@launchIO

            resetFilters()
            if (!getIncognitoState.await(source.id)) {
                sourcePreferences.lastUsedSource.set(source.id)
            }

            getSavedSearchBySourceId.subscribe(source.id)
                .onEach { searches ->
                    val sorted = searches
                        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, SavedSearch::name))
                        .toImmutableList()
                    mutableState.update { it.copy(savedSearches = sorted) }
                }
                .launchIn(viewModelScope)

            getFeedSavedSearchBySourceId.subscribe(source.id)
                .onEach { feeds ->
                    val items = buildRows(source, feeds)
                    mutableState.update { it.copy(items = items) }
                    getFeed(items)
                }
                .launchIn(viewModelScope)
        }
    }

    private suspend fun buildRows(
        source: CatalogueSource,
        feeds: List<FeedSavedSearch>,
    ): ImmutableList<MangaSourceFeedUI> {
        val savedSearches = getSavedSearchBySourceId.await(source.id).associateBy { it.id }
        val loaded = state.value.items.associate { it.id to it.results }

        val rows = listOfNotNull(
            MangaSourceFeedUI.Latest(null).takeIf { source.supportsLatest },
            MangaSourceFeedUI.Browse(null),
        ) + feeds.mapNotNull { feed ->
            savedSearches[feed.savedSearch]?.let { MangaSourceFeedUI.SourceSavedSearch(feed, it, null) }
        }
        // A reordered or removed row keeps what the others already show while they are asked again
        return rows.map { it.withResults(loaded[it.id]) }.toImmutableList()
    }

    /** Requests every row again, keeping the current results until the new ones arrive or if they fail. */
    fun refresh() {
        if (catalogueSource == null) return
        mutableState.update { it.copy(isRefreshing = true) }
        getFeed(state.value.items)
    }

    private fun getFeed(rows: List<MangaSourceFeedUI>) {
        val source = catalogueSource ?: return
        val hideInLibrary = sourcePreferences.hideInLibraryFeedItems.get()
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            rows.map { row ->
                async {
                    var error: Throwable? = null
                    val titles = try {
                        val page = withContext(dispatcher) {
                            when (row) {
                                is MangaSourceFeedUI.Browse -> source.getPopularManga(1)

                                is MangaSourceFeedUI.Latest -> source.getLatestUpdates(1)

                                is MangaSourceFeedUI.SourceSavedSearch -> source.getSearchManga(
                                    1,
                                    row.savedSearch.query.orEmpty(),
                                    filtersOf(source, row.savedSearch) ?: FilterList(),
                                )
                            }
                        }.mangas
                        withIOContext {
                            page.distinctBy { it.url }
                                .map { networkToLocalManga.await(it.toDomainManga(source.id)) }
                                .filter { !hideInLibrary || !it.favorite }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        // Extension code: it may throw anything, and one failing row must not take the page down
                        error = e
                        emptyList()
                    }

                    val rowError = error
                    if (rowError != null && !row.results.isNullOrEmpty()) return@async

                    mutableState.update { state ->
                        state.copy(
                            items = state.items.map { item ->
                                if (item.id == row.id) item.withResults(titles) else item
                            }.toImmutableList(),
                            errors = if (rowError != null) {
                                state.errors + (row.id to rowError)
                            } else {
                                state.errors - row.id
                            },
                        )
                    }
                }
            }.awaitAll()
            mutableState.update { it.copy(isRefreshing = false) }
        }
    }

    /** The filters of [savedSearch] applied to this source's list, or null if they no longer fit it. */
    private fun filtersOf(source: CatalogueSource, savedSearch: SavedSearch): FilterList? {
        return runCatching {
            val filters = source.getFilterList()
            savedSearch.filtersJson?.let {
                MangaFilterSerializer.deserialize(filters, Json.decodeFromString<JsonArray>(it))
            }
            filters
        }.getOrNull()
    }

    fun resetFilters() {
        val source = catalogueSource ?: return
        // An extension that fails to build its filters leaves the page without them
        val filters = runCatching { source.getFilterList() }.getOrElse { FilterList() }
        mutableState.update { it.copy(filters = filters) }
    }

    fun setFilters(filters: FilterList) {
        mutableState.update { it.copy(filters = filters) }
    }

    /** The current filters, in the form the browse screen takes them. */
    fun serializedFilters(): String? {
        return runCatching { Json.encodeToString(MangaFilterSerializer.serialize(state.value.filters)) }.getOrNull()
    }

    fun search(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    /** Asks before adding [savedSearch] as a row of this page; returns false if the page is full. */
    suspend fun requestAddToFeed(savedSearch: SavedSearch): Boolean {
        if (isFeedFull(countFeedSavedSearchBySourceId.await(sourceId).toInt())) return false
        showDialog(Dialog.AddFeed(savedSearch.id, savedSearch.name))
        return true
    }

    fun createFeed(savedSearchId: Long) {
        viewModelScope.launchNonCancellable {
            insertFeedSavedSearch.await(
                FeedSavedSearch(
                    id = -1,
                    source = sourceId,
                    savedSearch = savedSearchId,
                    global = false,
                    feedOrder = 0,
                ),
            )
        }
    }

    fun deleteFeed(feed: FeedSavedSearch) {
        viewModelScope.launchNonCancellable {
            deleteFeedSavedSearchById.await(feed.id)
        }
    }

    fun moveUp(feed: FeedSavedSearch) {
        viewModelScope.launchNonCancellable {
            orderMutex.withLock { reorderFeed.moveUp(feed, false) }
        }
    }

    fun moveDown(feed: FeedSavedSearch) {
        viewModelScope.launchNonCancellable {
            orderMutex.withLock { reorderFeed.moveDown(feed, false) }
        }
    }

    fun sortAlphabetically() {
        val updates = state.value.items
            .filterIsInstance<MangaSourceFeedUI.SourceSavedSearch>()
            .sortedBy { it.savedSearch.name }
            .mapIndexed { index, row -> FeedSavedSearchUpdate(id = row.feed.id, feedOrder = index.toLong()) }
        viewModelScope.launchNonCancellable {
            orderMutex.withLock { reorderFeed.sortAlphabetically(updates) }
        }
    }

    fun showDialog(dialog: Dialog) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    fun dismissDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    @Composable
    fun getManga(initialManga: Manga): State<Manga> {
        return produceState(initialValue = initialManga) {
            getManga.subscribe(initialManga.url, initialManga.source)
                .collect { manga -> if (manga != null) value = manga }
        }
    }

    sealed interface Dialog {
        data object Filter : Dialog
        data class AddFeed(val savedSearchId: Long, val name: String) : Dialog
        data class DeleteFeed(val feed: FeedSavedSearch) : Dialog
        data class FeedActions(
            val row: MangaSourceFeedUI.SourceSavedSearch,
            val canMoveUp: Boolean,
            val canMoveDown: Boolean,
        ) : Dialog
        data object SortAlphabetically : Dialog
    }
}

@Immutable
data class MangaSourceFeedState(
    val source: MangaSource? = null,
    val searchQuery: String? = null,
    val items: ImmutableList<MangaSourceFeedUI> = persistentListOf(),
    val filters: FilterList = FilterList(),
    val savedSearches: ImmutableList<SavedSearch> = persistentListOf(),
    val dialog: MangaSourceFeedViewModel.Dialog? = null,
    val isRefreshing: Boolean = false,
    val errors: Map<Long, Throwable> = emptyMap(),
) {
    val isLoading
        get() = items.isEmpty()
}
