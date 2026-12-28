package eu.kanade.tachiyomi.ui.browse.feed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.util.fastAny
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.entries.anime.model.toDomainAnime
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.FeedItemUI
import eu.kanade.presentation.browse.FeedSource
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.MangaFilterSerializer
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.withSourceCover
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.anime.interactor.DeleteFeedSavedSearchById
import tachiyomi.domain.source.anime.interactor.GetFeedSavedSearchGlobal
import tachiyomi.domain.source.anime.interactor.GetSavedSearchBySourceId
import tachiyomi.domain.source.anime.interactor.GetSavedSearchGlobalFeed
import tachiyomi.domain.source.anime.interactor.InsertFeedSavedSearch
import tachiyomi.domain.source.anime.interactor.ReorderFeed
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.source.local.entries.manga.isLocal
import xyz.nulldev.ts.api.http.serializer.FilterSerializer
import java.util.concurrent.Executors
import tachiyomi.domain.entries.anime.model.Anime as DomainAnime
import tachiyomi.domain.entries.manga.model.Manga as DomainManga

/**
 * Presenter of [feedTab]
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
open class FeedScreenModel(
    val sourceManager: AnimeSourceManager,
    val mangaSourceManager: MangaSourceManager,
    private val getEnabledMangaSources: GetEnabledMangaSources,
    val sourcePreferences: SourcePreferences,
    private val getAnime: GetAnime,
    val networkToLocalAnime: NetworkToLocalAnime,
    private val getMangaInteractor: GetManga,
    val networkToLocalManga: NetworkToLocalManga,
    private val getFeedSavedSearchGlobal: GetFeedSavedSearchGlobal,
    private val getSavedSearchGlobalFeed: GetSavedSearchGlobalFeed,
    private val getSavedSearchBySourceId: GetSavedSearchBySourceId,
    private val insertFeedSavedSearch: InsertFeedSavedSearch,
    private val deleteFeedSavedSearchById: DeleteFeedSavedSearchById,
    // KMK -->
    private val reorderFeed: ReorderFeed,
    // KMK <--
) : ViewModel() {

    private val mutableState = MutableStateFlow(FeedScreenState())
    val state: StateFlow<FeedScreenState> = mutableState.asStateFlow()

    private val _events = Channel<Event>(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    private val coroutineDispatcher = Executors.newFixedThreadPool(1).asCoroutineDispatcher()
    var pushed: Boolean = false
    private val orderMutex = Mutex()

    init {
        getFeedSavedSearchGlobal.subscribe()
            .distinctUntilChanged()
            .onEach {
                // The kind of a feed follows from its source, so wait until the anime sources are there
                sourceManager.isInitialized.first { initialized -> initialized }
                val loaded = state.value.items.orEmpty().associateBy { item -> item.feed.id }
                val items = withIOContext {
                    getSourcesToGetFeed(it).map { (feed, savedSearch) ->
                        val item = createCatalogueSearchItem(feed, savedSearch)
                        // Reordering, adding or removing a feed keeps what the other rows already show
                        val previous = loaded[feed.id]?.takeIf { old -> old.savedSearch == savedSearch }
                        item.copy(results = previous?.results, mangaResults = previous?.mangaResults)
                    }
                }
                mutableState.update { state ->
                    state.copy(
                        items = items,
                    )
                }
                getFeed(items.filter { item -> item.results == null && item.mangaResults == null })
            }
            .catch { _events.send(Event.FailedFetchingSources) }
            .launchIn(viewModelScope)
    }

    fun init() {
        pushed = false
        reload { true }
    }

    /** Pull to refresh: only the feeds of the kind on screen are asked again. */
    fun refresh(media: BrowseMedia) = reload { it.media == media }

    private fun reload(which: (FeedItemUI) -> Boolean) {
        viewModelScope.launchIO {
            val newItems = state.value.items
                ?.map { if (which(it)) it.copy(results = null, mangaResults = null) else it }
                ?: return@launchIO
            mutableState.update { state ->
                state.copy(
                    items = newItems,
                )
            }
            getFeed(newItems.filter(which))
        }
    }

    fun openAddDialog(media: BrowseMedia) {
        viewModelScope.launchIO {
            val items = state.value.items ?: return@launchIO
            if (isFeedFull(items.count { it.media == media })) {
                _events.send(Event.TooManyFeeds)
                return@launchIO
            }
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.AddFeed(getEnabledSources(media)),
                )
            }
        }
    }

    fun openAddSearchDialog(source: FeedSource) {
        viewModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.AddFeedSearch(
                        source,
                        (
                            // KMK -->
                            // (if (source.supportsLatest) persistentListOf(null) else persistentListOf()) +
                            persistentListOf(null) +
                                // KMK <-->
                                getSourceSavedSearches(source.id)
                            ).toImmutableList(),
                    ),
                )
            }
        }
    }

    fun openDeleteDialog(feed: FeedSavedSearch) {
        viewModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.DeleteFeed(feed),
                )
            }
        }
    }

    // KMK -->
    fun openActionsDialog(
        feed: FeedItemUI,
        canMoveUp: Boolean,
        canMoveDown: Boolean,
    ) {
        viewModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.FeedActions(
                        feedItem = feed,
                        canMoveUp = canMoveUp,
                        canMoveDown = canMoveDown,
                    ),
                )
            }
        }
    }
    // KMK <--

    /** The sources of one kind, pinned first. */
    private suspend fun getEnabledSources(media: BrowseMedia): ImmutableList<FeedSource> {
        val sources = if (media == BrowseMedia.Watch) {
            val languages = sourcePreferences.enabledLanguages.get()
            val disabled = sourcePreferences.disabledAnimeSources.get()
            sourceManager.getVisibleCatalogueSources()
                .filter { it.lang in languages && it.id.toString() !in disabled }
                .map(FeedSource::Anime)
        } else {
            getEnabledMangaSources.subscribe().first()
                .distinctBy { it.id }
                .mapNotNull { mangaSourceManager.get(it.id) as? CatalogueSource }
                .filterNot { it.isLocal() || it is LocalNovelSource }
                .filter { (it is NovelSource) == (media == BrowseMedia.Novels) }
                .map(FeedSource::Manga)
        }
        val pinned = if (media == BrowseMedia.Watch) {
            sourcePreferences.pinnedAnimeSources.get()
        } else {
            sourcePreferences.pinnedMangaSources.get()
        }

        return sources
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { "(${it.lang}) ${it.name}" })
            .sortedBy { it.id.toString() !in pinned }
            .toImmutableList()
    }

    private suspend fun getSourceSavedSearches(sourceId: Long): ImmutableList<SavedSearch> {
        return getSavedSearchBySourceId.await(sourceId).toImmutableList()
    }

    fun createFeed(source: FeedSource, savedSearch: SavedSearch?) {
        viewModelScope.launchNonCancellable {
            insertFeedSavedSearch.await(
                FeedSavedSearch(
                    id = -1,
                    source = source.id,
                    savedSearch = savedSearch?.id,
                    global = true,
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

    // KMK -->
    fun moveUp(feed: FeedSavedSearch, media: BrowseMedia) = move(feed, media, -1)

    fun moveDown(feed: FeedSavedSearch, media: BrowseMedia) = move(feed, media, 1)

    private fun move(feed: FeedSavedSearch, media: BrowseMedia, delta: Int) {
        val kind = idsOf(media).toSet()
        applyOrder { all -> moveWithinKind(all, kind, feed.id, delta) }
    }

    fun sortAlphabetically(media: BrowseMedia) {
        val sorted = state.value.items
            ?.filter { it.media == media }
            ?.sortedBy { it.title }
            ?.map { it.feed.id }
            ?: return
        applyOrder { all -> reorderWithinKind(all, sorted) }
    }

    private fun idsOf(media: BrowseMedia): List<Long> {
        return state.value.items.orEmpty().filter { it.media == media }.map { it.feed.id }
    }

    /** Reads the stored order and writes the new one under a lock, so that quick taps build on each other. */
    private fun applyOrder(newOrder: (List<Long>) -> List<Long>) {
        viewModelScope.launchNonCancellable {
            orderMutex.withLock {
                val current = getFeedSavedSearchGlobal.await()
                reorderFeed.sortAlphabetically(feedOrderUpdates(current, newOrder(current.map { it.id })))
            }
        }
    }
    // KMK <--

    private suspend fun getSourcesToGetFeed(
        feedSavedSearch: List<FeedSavedSearch>,
    ): List<
        Pair<
            FeedSavedSearch,
            SavedSearch?,
            >,
        > {
        val savedSearches = getSavedSearchGlobalFeed.await()
            .associateBy { it.id }
        return feedSavedSearch
            .map { it to savedSearches[it.savedSearch] }
    }

    /**
     * Creates a catalogue search item
     */
    private suspend fun createCatalogueSearchItem(
        feed: FeedSavedSearch,
        savedSearch: SavedSearch?,
    ): FeedItemUI {
        val source = sourceManager.get(feed.source) as? AnimeCatalogueSource
        val mangaSource = if (source == null) mangaSourceManager.get(feed.source) as? CatalogueSource else null
        val missing = source == null && mangaSource == null
        val animeStub = if (missing) sourceManager.getOrStub(feed.source).takeIf { it.name.isNotBlank() } else null
        val mangaStub = if (missing) mangaSourceManager.getOrStub(feed.source).takeIf { it.name.isNotBlank() } else null

        val displayName = source?.name ?: mangaSource?.name ?: animeStub?.name ?: mangaStub?.name
            ?: feed.source.toString()
        val displayLang = source?.lang ?: mangaSource?.lang
        return FeedItemUI(
            feed = feed,
            savedSearch = savedSearch,
            source = source,
            title = savedSearch?.name ?: displayName,
            subtitle = if (savedSearch != null) {
                displayName
            } else {
                LocaleHelper.getLocalizedDisplayName(displayLang)
            },
            results = null,
            mangaSource = mangaSource,
            mangaResults = null,
            media = feedMediaOf(
                sourceId = feed.source,
                animeInstalled = source != null,
                mangaInstalled = mangaSource != null,
                novelInstalled = mangaSource is NovelSource,
                animeRemembered = animeStub != null,
                mangaRemembered = mangaStub != null,
            ),
        )
    }

    // KMK -->
    private val hideInLibraryFeedItems = sourcePreferences.hideInLibraryFeedItems
    // KMK <--

    /**
     * Initiates get manga per feed.
     */
    private fun getFeed(feedSavedSearch: List<FeedItemUI>) {
        viewModelScope.launch {
            feedSavedSearch.map { itemUI ->
                async {
                    if (itemUI.mangaSource != null) {
                        val mangaPage = try {
                            withContext(coroutineDispatcher) {
                                if (itemUI.savedSearch == null) {
                                    if (itemUI.mangaSource.supportsLatest) {
                                        itemUI.mangaSource.getLatestUpdates(1)
                                    } else {
                                        itemUI.mangaSource.getPopularManga(1)
                                    }
                                } else {
                                    itemUI.mangaSource.getSearchManga(
                                        1,
                                        itemUI.savedSearch.query.orEmpty(),
                                        getMangaFilterList(itemUI.savedSearch, itemUI.mangaSource),
                                    )
                                }
                            }.mangas
                        } catch (e: Exception) {
                            emptyList()
                        }
                        val result = withIOContext {
                            itemUI.copy(
                                mangaResults = mangaPage.map { it.toDomainManga(itemUI.mangaSource.id) }
                                    .filter { !hideInLibraryFeedItems.get() || !it.favorite },
                            )
                        }
                        mutableState.update { state ->
                            state.copy(
                                items = state.items?.map {
                                    if (it.feed.id ==
                                        result.feed.id
                                    ) {
                                        it.copy(mangaResults = result.mangaResults)
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                        return@async
                    }
                    val page = try {
                        if (itemUI.source != null) {
                            withContext(coroutineDispatcher) {
                                if (itemUI.savedSearch == null) {
                                    // KMK -->
                                    if (itemUI.source.supportsLatest) {
                                        // KMK <--
                                        itemUI.source.getLatestUpdates(1)
                                        // KMK -->
                                    } else {
                                        itemUI.source.getPopularAnime(1)
                                    }
                                    // KMK <--
                                } else {
                                    itemUI.source.getSearchAnime(
                                        1,
                                        itemUI.savedSearch.query.orEmpty(),
                                        getFilterList(itemUI.savedSearch, itemUI.source),
                                    )
                                }
                            }.animes
                        } else {
                            emptyList()
                        }
                    } catch (e: Exception) {
                        emptyList()
                    }

                    val result = withIOContext {
                        itemUI.copy(
                            results = page.map {
                                // KMK -->
                                it.toDomainAnime(itemUI.source!!.id)
                            }
                                .filter { !hideInLibraryFeedItems.get() || !it.favorite },
                            // KMK <--
                        )
                    }

                    mutableState.update { state ->
                        state.copy(
                            items = state.items?.map {
                                if (it.feed.id == result.feed.id) it.copy(results = result.results) else it
                            },
                        )
                    }
                }
            }.awaitAll()
        }
    }

    private val filterSerializer = FilterSerializer()

    private fun getFilterList(savedSearch: SavedSearch, source: AnimeCatalogueSource): AnimeFilterList {
        val filters = savedSearch.filtersJson ?: return AnimeFilterList()
        return runCatching {
            val originalFilters = source.getFilterList()
            filterSerializer.deserialize(
                filters = originalFilters,
                json = Json.decodeFromString(filters),
            )
            originalFilters
        }.getOrElse { AnimeFilterList() }
    }

    private fun getMangaFilterList(savedSearch: SavedSearch, source: CatalogueSource): FilterList {
        val filters = savedSearch.filtersJson ?: return FilterList()
        return runCatching {
            val originalFilters = source.getFilterList()
            MangaFilterSerializer.deserialize(
                filters = originalFilters,
                json = Json.decodeFromString(filters),
            )
            originalFilters
        }.getOrElse { FilterList() }
    }

    @Composable
    fun getMangaEntry(initialManga: DomainManga): State<DomainManga> {
        return produceState(initialValue = initialManga) {
            getMangaInteractor.subscribe(initialManga.url, initialManga.source)
                .collectLatest { manga ->
                    value = manga ?: initialManga
                }
        }
    }

    @Composable
    fun getManga(initialanime: DomainAnime): State<DomainAnime> {
        return produceState(initialValue = initialanime) {
            getAnime.subscribe(initialanime.url, initialanime.source)
                .collectLatest { anime ->
                    value = anime
                        ?.withSourceCover(initialanime)
                        // KMK -->
                        ?: initialanime
                    // KMK <--
                }
        }
    }
    override fun onCleared() {
        super.onCleared()
        coroutineDispatcher.close()
    }

    // KMK -->
    fun showDialog(dialog: Dialog) {
        if (!state.value.isLoading) {
            mutableState.update {
                it.copy(dialog = dialog)
            }
        }
    }
    // KMK <--

    fun dismissDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed class Dialog {
        data class AddFeed(val options: ImmutableList<FeedSource>) : Dialog()
        data class AddFeedSearch(val source: FeedSource, val options: ImmutableList<SavedSearch?>) : Dialog()
        data class DeleteFeed(val feed: FeedSavedSearch) : Dialog()

        // KMK -->
        data class FeedActions(
            val feedItem: FeedItemUI,
            val canMoveUp: Boolean,
            val canMoveDown: Boolean,
        ) : Dialog()

        data object SortAlphabetically : Dialog()
        // KMK <--
    }

    sealed class Event {
        data object FailedFetchingSources : Event()
        data object TooManyFeeds : Event()
    }
}

data class FeedScreenState(
    val dialog: FeedScreenModel.Dialog? = null,
    val items: List<FeedItemUI>? = null,
) {
    val isLoading
        get() = items == null

    val isEmpty
        get() = items.isNullOrEmpty()

    val isLoadingItems
        get() = items?.fastAny {
            (it.source != null && it.results == null) ||
                (it.mangaSource != null && it.mangaResults == null)
        } != false
}

const val MAX_FEED_ITEMS = 20
