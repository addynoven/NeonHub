package eu.kanade.tachiyomi.ui.home.rows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.FeedSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.core.navigation.AnimeRoute
import mihon.core.navigation.BrowseAnimeSourceRoute
import mihon.core.navigation.BrowseMangaSourceRoute
import mihon.core.navigation.GlobalAnimeSearchRoute
import mihon.core.navigation.GlobalMangaSearchRoute
import mihon.core.navigation.HomeRowGridRoute
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.history.anime.interactor.GetAnimeHistory
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.home.AuthorRule
import tachiyomi.domain.home.HomeIndex
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowOrder
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.source.anime.interactor.GetRemoteAnime
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.domain.source.manga.interactor.GetRemoteManga

/** A row as the Edit screen lists it, shown on Home or not. */
data class HomeEditRow(val spec: HomeRowSpec, val sourceName: String = "", val savedSearchName: String? = null)

/** A Feed row offered to be copied to Home. */
data class HomeFeedChoice(val feed: FeedSavedSearch, val sourceName: String, val savedSearchName: String?)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class NeonHomeViewModel(
    private val store: HomeStore,
    private val loader: HomeLoader,
    private val habits: HomeHabits,
    private val sources: HomeSources,
    private val sourcePreferences: SourcePreferences,
    private val uiPreferences: UiPreferences,
    private val getMangaHistory: GetMangaHistory,
    private val getAnimeHistory: GetAnimeHistory,
    private val networkToLocalManga: NetworkToLocalManga,
    private val networkToLocalAnime: NetworkToLocalAnime,
) : ViewModel() {

    data class State(
        val content: HomeContent? = null,
        /** Rows whose request failed this time and have nothing saved to show. */
        val failed: Set<String> = emptySet(),
        val editRows: List<HomeEditRow>? = null,
        val suggestions: List<HomeSuggestion> = emptyList(),
        val refreshing: Boolean = false,
    )

    /** The one switch of what Home hides, the same one Settings shows. */
    val showAdult = uiPreferences.showHomeAdult

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    /** Rows already asked for while this screen lived, so scrolling back does not ask again. */
    private val asked = mutableSetOf<String>()
    private var fetches: Map<String, Long> = emptyMap()

    /** Counts the visits: related titles saved on another screen change none of the flows Home watches. */
    private val visits = MutableStateFlow(0)

    init {
        viewModelScope.launchIO {
            combine(
                store.subscribeRows(),
                store.subscribeItems(),
                store.subscribeFetches(),
                combine(
                    getMangaHistory.subscribeEntries(""),
                    getAnimeHistory.subscribeEntries(""),
                    sourcePreferences.hideNsfwSource.changes(),
                    uiPreferences.showHomeAdult.changes(),
                    visits,
                ) { _, _, _, _, _ -> },
            ) { rows, items, fetched, _ -> Triple(rows, items, fetched) }
                .collectLatest { (rows, items, fetched) ->
                    fetches = fetched.toMap()
                    try {
                        val content = loader.load(
                            rows,
                            items.groupBy({ it.first }, { it.second }),
                            fetches,
                        )
                        mutableState.update { it.copy(content = content) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to build Home" }
                        mutableState.update { it.copy(content = it.content ?: HomeContent(null, emptyList())) }
                    }
                }
        }
    }

    /** The screen came into view, maybe back from somewhere that saved something Home shows. */
    fun onShown() {
        visits.update { it + 1 }
    }

    /** An extension row came into view: asks its extension again when what is saved is old. */
    fun onRowShown(row: HomeRow) {
        val spec = row.spec
        if (spec.type == HomeRowType.CONTINUE || spec.type == HomeRowType.BECAUSE) return
        if (!loader.isStale(spec, fetches) || !asked.add(spec.key)) return
        viewModelScope.launchIO { fetch(spec) }
    }

    fun retry(spec: HomeRowSpec) {
        mutableState.update { it.copy(failed = it.failed - spec.key) }
        asked.add(spec.key)
        viewModelScope.launchIO { fetch(spec) }
    }

    /** Builds the stored rows again and asks every extension row anew. */
    fun refresh() {
        if (state.value.refreshing) return
        // Set here, not in the coroutine: a second call right after must see it
        mutableState.update { it.copy(refreshing = true, failed = emptySet()) }
        asked.clear()
        visits.update { it + 1 }
        val fetches = state.value.content?.rows.orEmpty()
            .map { it.spec }
            .filter { it.type != HomeRowType.CONTINUE && it.type != HomeRowType.BECAUSE }
            .map { spec ->
                asked.add(spec.key)
                suspend { fetch(spec) }
            }
        viewModelScope.launchIO {
            refreshHome(fetches) { refreshing -> mutableState.update { it.copy(refreshing = refreshing) } }
        }
    }

    private suspend fun fetch(spec: HomeRowSpec) {
        try {
            val source = sources.get(spec.source) ?: return
            val items = if (spec.type.isAuthor) {
                searchPerson(source, spec.person.orEmpty())
            } else {
                val search = spec.savedSearch?.let { id -> store.savedSearches().firstOrNull { it.id == id } }
                sources.row(source, spec.type, search)
            }
            store.saveItems(spec.key, items, System.currentTimeMillis())
            // Its age decides from here on; a failed row stays in the set until Refresh
            asked.remove(spec.key)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Not remembered as "nothing found": the next visit tries again
            logcat(LogPriority.WARN, e) { "Home row ${spec.key} failed" }
            mutableState.update { it.copy(failed = it.failed + spec.key) }
        }
    }

    private suspend fun searchPerson(source: HomeSources.Source, person: String) = run {
        val (author, artist) = sources.authorModes(source)
        // Details already stored for this extension's titles, to check a text search against
        val known = HomeIndex(store.titles()).visible
            .filter { it.source == source.id }
            .associate { it.url to listOfNotNull(it.author, it.artist) }
        AuthorRule.search(
            person = person,
            modes = AuthorRule.searchModes(author, artist),
            run = { mode -> sources.byPerson(source, person, mode) },
            titleOf = { it.item.title },
            creditsOf = { result -> result.credits ?: known[result.item.url]?.takeIf { it.isNotEmpty() } },
        ).map { it.item }
    }

    /** Where a tap on a cover goes. */
    suspend fun routeFor(card: HomeCard): NavKey = withIOContext {
        val entryId = card.entryId
        val source = card.source
        val url = card.url
        when {
            entryId != null -> if (card.isAnime) AnimeRoute(entryId) else MangaRoute(entryId)

            source != null && url != null && sources.get(source) != null -> if (card.isAnime) {
                val anime = Anime.create().copy(
                    url = url,
                    ogTitle = card.title,
                    thumbnailUrl = card.coverUrl,
                    source = source,
                )
                AnimeRoute(networkToLocalAnime.await(anime).id, true)
            } else {
                val manga = Manga.create().copy(
                    url = url,
                    ogTitle = card.title,
                    thumbnailUrl = card.coverUrl,
                    source = source,
                )
                MangaRoute(networkToLocalManga.await(manga).id, true)
            }

            card.isAnime -> GlobalAnimeSearchRoute(card.title)

            else -> GlobalMangaSearchRoute(card.title)
        }
    }

    /** Where a tap on a row's title goes. */
    suspend fun routeFor(row: HomeRow): NavKey? = withIOContext {
        val spec = row.spec
        when (spec.type) {
            HomeRowType.BECAUSE, HomeRowType.AUTHOR, HomeRowType.PINNED_AUTHOR -> HomeRowGridRoute(spec.key)

            HomeRowType.POPULAR, HomeRowType.LATEST, HomeRowType.SEARCH -> {
                val source = sources.get(spec.source) ?: return@withIOContext null
                val latest = spec.type == HomeRowType.LATEST && source.supportsLatest
                sourcePreferences.lastUsedSource.set(spec.source)
                if (source.isAnime) {
                    BrowseAnimeSourceRoute(
                        spec.source,
                        listingQuery = when {
                            spec.savedSearch != null -> null
                            latest -> GetRemoteAnime.QUERY_LATEST
                            else -> GetRemoteAnime.QUERY_POPULAR
                        },
                        savedSearch = spec.savedSearch,
                    )
                } else {
                    BrowseMangaSourceRoute(
                        spec.source,
                        listingQuery = when {
                            spec.savedSearch != null -> null
                            latest -> GetRemoteManga.QUERY_LATEST
                            else -> GetRemoteManga.QUERY_POPULAR
                        },
                        savedSearch = spec.savedSearch,
                    )
                }
            }

            HomeRowType.CONTINUE, HomeRowType.TAG -> null
        }
    }

    // Edit Home

    fun loadEdit() {
        viewModelScope.launchIO {
            val stored = store.rows()
            val automatic = state.first { it.content != null }.content!!.rows
                .map { it.spec }
                // The rows of single titles are listed apart, they are not moved one by one
                .filter { it.type.isAutomatic && it.type != HomeRowType.BECAUSE }
            // Continue and "because you read" can be moved or removed even while they have nothing to show
            val always = listOf(HomeRowType.CONTINUE, HomeRowType.BECAUSE)
                .map { HomeRowKeys.spec(it) }
            val searches = store.savedSearches().associateBy { it.id }
            val rows = HomeRowOrder.order((always + automatic).distinctBy { it.key }, stored).map { spec ->
                HomeEditRow(
                    spec,
                    sourceName = if (spec.source != 0L) sources.get(spec.source)?.name.orEmpty() else "",
                    savedSearchName = spec.savedSearch?.let { searches[it]?.name },
                )
            }
            mutableState.update { it.copy(editRows = rows) }
            val suggestions = habits.suggestions(rows.mapTo(HashSet()) { it.spec.key })
            mutableState.update { it.copy(suggestions = suggestions) }
        }
    }

    fun reorder(rows: List<HomeEditRow>) {
        mutableState.update { it.copy(editRows = rows) }
        viewModelScope.launchNonCancellable {
            store.save(HomeRowOrder.positioned(rows.map { it.spec }))
        }
    }

    fun remove(row: HomeEditRow) = edit { store.remove(row.spec) }

    /** Takes the "because you read" row of one title off for good. */
    fun hide(row: HomeRow) = edit { store.remove(row.spec) }

    fun add(type: HomeRowType, source: Long = 0, savedSearch: Long? = null) = edit {
        store.add(type, source, savedSearch)
    }

    fun accept(suggestion: HomeSuggestion) = edit { habits.accept(suggestion) }

    fun dismiss(suggestion: HomeSuggestion) = edit { habits.dismiss(suggestion) }

    private fun edit(change: suspend () -> Unit) {
        viewModelScope.launchNonCancellable {
            change()
            loadEdit()
        }
    }

    suspend fun addableSources(): List<FeedSource> = withIOContext { sources.addable() }

    suspend fun savedSearchesOf(source: Long): List<SavedSearch> = withIOContext {
        store.savedSearches().filter { it.source == source }
    }

    suspend fun feedChoices(): List<HomeFeedChoice> = withIOContext {
        val searches = store.savedSearches().associateBy { it.id }
        store.feeds().mapNotNull { feed ->
            val source = sources.get(feed.source)?.takeIf(sources::isShown) ?: return@mapNotNull null
            HomeFeedChoice(feed, source.name, feed.savedSearch?.let { searches[it]?.name })
        }.distinctBy { it.feed.source to it.feed.savedSearch }
    }
}
