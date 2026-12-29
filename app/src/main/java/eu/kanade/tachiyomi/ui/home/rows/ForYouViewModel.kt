package eu.kanade.tachiyomi.ui.home.rows

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.manga.interactor.GetMangaIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.util.system.isOnline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.history.anime.interactor.GetAnimeHistory
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.home.ForYouCache
import tachiyomi.domain.home.ForYouCandidate
import tachiyomi.domain.home.ForYouCandidates
import tachiyomi.domain.home.ForYouCard
import tachiyomi.domain.home.ForYouFacts
import tachiyomi.domain.home.ForYouFetcher
import tachiyomi.domain.home.ForYouKind
import tachiyomi.domain.home.ForYouPreparer
import tachiyomi.domain.home.ForYouRow
import tachiyomi.domain.home.ForYouSaved
import tachiyomi.domain.home.ForYouShow
import tachiyomi.domain.home.ForYouStable
import tachiyomi.domain.home.ForYouTop
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType

/** The "For you" part of Home: what is shown of the saved rows, and preparing more while it is on screen. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ForYouViewModel(
    private val store: HomeStore,
    private val sources: HomeSources,
    private val catalog: ForYouCatalog,
    private val uiPreferences: UiPreferences,
    private val sourcePreferences: SourcePreferences,
    private val basePreferences: BasePreferences,
    private val getMangaHistory: GetMangaHistory,
    private val getAnimeHistory: GetAnimeHistory,
    private val getMangaIncognitoState: GetMangaIncognitoState,
    private val getAnimeIncognitoState: GetAnimeIncognitoState,
    private val context: Context,
) : ViewModel() {

    data class State(
        val rows: List<HomeRow> = emptyList(),
        /** Whether the saved rows have been read; before that there is no end to show. */
        val ready: Boolean = false,
        /** Whether more rows are being asked for right now. */
        val preparing: Boolean = false,
        /** Whether a candidate is left that may still be asked for: not yet the end of the list. */
        val more: Boolean = true,
    )

    /** The one switch of this part. */
    val enabled = uiPreferences.showHomeForYou

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    val hasHidden: Flow<Boolean> = store.subscribeRows()
        .map { rows -> rows.any { it.type == HomeRowType.FOR_YOU && it.hidden } }

    /** What the history and the switches say, built once for each change of them. */
    private class Snapshot(
        val candidates: List<ForYouCandidate>,
        /** Those that may be asked for: not of an extension read in incognito. */
        val sendable: List<ForYouCandidate>,
        val facts: ForYouFacts,
        /** The switches it was built with. */
        val rules: Any,
        val allows: () -> suspend (ForYouCard) -> Boolean,
    )

    private val snapshot = MutableStateFlow<Snapshot?>(null)
    private val saved = MutableStateFlow<List<ForYouSaved>?>(null)

    /** The top part of Home, which this part never repeats. */
    private val top = MutableStateFlow<HomeContent?>(null)
    private val visits = MutableStateFlow(0)

    /** The furthest row the user has seen; what is above it does not change under them. */
    private val lastSeen = MutableStateFlow<String?>(null)

    /** Whether the user can scroll no further. */
    private val atEnd = MutableStateFlow(false)

    @Volatile
    private var onScreen: Set<String> = emptySet()

    @Volatile
    private var shownKeys: List<String> = emptyList()
    private var shownRules: Any? = null
    private var shownHidden: Set<String> = emptySet()

    private val cache = object : ForYouCache {
        override suspend fun rows() = store.forYouRows()

        override suspend fun save(rows: List<ForYouSaved>) {
            store.saveForYou(rows)
            saved.value = store.forYouRows()
        }
    }

    private val preparer = ForYouPreparer(
        cache = cache,
        fetcher = object : ForYouFetcher by catalog {
            override suspend fun fetch(candidate: ForYouCandidate): List<ForYouCard>? {
                mutableState.update { it.copy(preparing = true) }
                return catalog.fetch(candidate)
            }
        },
        isOnline = { context.isOnline() },
        now = System::currentTimeMillis,
        isEnabled = { enabled.get() },
    )

    init {
        viewModelScope.launchIO {
            // Nothing is built for a screen that only reads the switch, as Edit Home
            top.filterNotNull().first()
            combine(
                getMangaHistory.subscribeEntries(""),
                getAnimeHistory.subscribeEntries(""),
                switches(),
                visits,
            ) { _, _, rules, _ -> rules }
                .conflate()
                .collect { rules ->
                    if (!enabled.get()) return@collect
                    try {
                        snapshot.value = withContext(Dispatchers.Default) { build(rules) }
                        if (saved.value == null) saved.value = store.forYouRows()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to choose the For you rows" }
                        mutableState.update { it.copy(ready = true, more = false) }
                    }
                }
        }
        viewModelScope.launchIO {
            combine(
                snapshot.filterNotNull(),
                saved.filterNotNull(),
                store.subscribeRows(),
                top.filterNotNull(),
                enabled.changes(),
            ) { snapshot, saved, stored, content, on -> Show(snapshot, saved, stored, content, on) }
                .collectLatest { show ->
                    val rows = if (show.enabled) rows(show) else emptyList()
                    mutableState.update { it.copy(rows = rows, ready = true) }
                }
        }
    }

    private class Show(
        val snapshot: Snapshot,
        val saved: List<ForYouSaved>,
        val stored: List<HomeRowSpec>,
        val content: HomeContent,
        val enabled: Boolean,
    )

    /** Everything that changes what may be shown or asked. */
    private fun switches(): Flow<List<Any>> = combine(
        listOf(
            enabled.changes(),
            uiPreferences.showHomeAdult.changes(),
            sourcePreferences.hideNsfwSource.changes(),
            sourcePreferences.disabledMangaSources.changes(),
            sourcePreferences.disabledAnimeSources.changes(),
            sourcePreferences.incognitoMangaExtensions.changes(),
            sourcePreferences.incognitoAnimeExtensions.changes(),
            basePreferences.incognitoMode.changes(),
        ),
    ) { it.toList() }.distinctUntilChanged()

    private suspend fun build(rules: Any): Snapshot {
        val titles = store.titles()
        catalog.titles = titles
        val usable = java.util.concurrent.ConcurrentHashMap<Pair<Boolean, Long>, Boolean>()
        suspend fun usable(isAnime: Boolean, source: Long) =
            usable[isAnime to source] ?: sources.isUsable(isAnime, source).also { usable[isAnime to source] = it }

        val adult = sources.AdultFilter()
        val hideNsfw = sources.hideNsfw
        val taste = titles.filter { usable(it.isAnime, it.source) && !adult.hides(it.isAnime, it.source, it.genres) }
        val candidates = ForYouCandidates.build(taste, System.currentTimeMillis())
        val sendable = candidates.filter {
            it.kind == ForYouKind.HALFWAY ||
                !if (it.isAnime) {
                    getAnimeIncognitoState.await(it.source)
                } else {
                    getMangaIncognitoState.await(it.source)
                }
        }
        return Snapshot(candidates, sendable, ForYouFacts(titles, System.currentTimeMillis()), rules) {
            // One filter for each look: it remembers the sources it asked about, and is not shared between threads
            val filter = sources.AdultFilter()
            val allows: suspend (ForYouCard) -> Boolean = { card ->
                val source = card.source
                (source == null || usable(card.isAnime, source)) &&
                    !(card.adult && (!filter.showAdult || hideNsfw)) &&
                    !filter.hides(card.isAnime, source, card.genres)
            }
            allows
        }
    }

    private fun hiddenForYou(stored: List<HomeRowSpec>): Set<String> =
        stored.filter { it.type == HomeRowType.FOR_YOU && it.hidden }.mapNotNullTo(HashSet()) { it.person }

    private suspend fun ready(
        snapshot: Snapshot,
        saved: List<ForYouSaved>,
        stored: List<HomeRowSpec>,
        content: HomeContent,
    ): List<ForYouRow> {
        val top = content.rows
        val keys = buildSet {
            top.forEach { row ->
                add(row.spec.key)
                // A saved search named after a genre is that genre's row
                row.savedSearchName?.let { add(HomeRowKeys.of(HomeRowType.TAG, row.spec.source, person = it)) }
            }
            // Hidden for good up there, so not brought back down here
            stored.filter { it.hidden && it.type != HomeRowType.FOR_YOU }.forEach { add(it.key) }
        }
        val cards = top.flatMap { row ->
            row.cards.orEmpty().map { ForYouCard(it.title, it.isAnime, null, it.source, it.url) }
        }
        return ForYouShow.rows(
            saved,
            snapshot.candidates,
            snapshot.facts,
            hiddenForYou(stored),
            ForYouTop(keys, cards),
            snapshot.allows(),
        )
    }

    private suspend fun rows(show: Show): List<HomeRow> = withContext(Dispatchers.Default) {
        var rows = ready(show.snapshot, show.saved, show.stored, show.content)
        // After a switch is turned or a hidden row brought back, everything allowed shows at once
        val hidden = hiddenForYou(show.stored)
        if (show.snapshot.rules == shownRules && hidden.containsAll(shownHidden)) {
            rows = ForYouStable.merge(shownKeys, lastSeen.value, rows)
        }
        shownRules = show.snapshot.rules
        shownHidden = hidden
        shownKeys = rows.map { it.key }
        rows.map { row ->
            HomeRow(
                spec = HomeRowKeys.spec(HomeRowType.FOR_YOU, row.candidate.source, person = row.key),
                forYou = row.candidate,
                cards = row.cards.map {
                    HomeCard(
                        it.title,
                        it.isAnime,
                        it.coverUrl,
                        entryId = it.entryId,
                        source = it.source,
                        url = it.url,
                        label = it.label,
                    )
                },
            )
        }
    }

    fun onTop(content: HomeContent) {
        top.value = content
    }

    /** The screen came into view, maybe back from somewhere that changed the history or the library. */
    fun onShown() {
        visits.update { it + 1 }
    }

    /** Whether the end of the list is on screen with nothing further to scroll to. */
    fun onEnd(reached: Boolean) {
        atEnd.value = reached
    }

    /** The rows of this part that are on screen. */
    fun onVisible(keys: List<String>) {
        onScreen = keys.toHashSet()
        val furthest = keys.maxByOrNull { shownKeys.indexOf(it) } ?: return
        if (shownKeys.indexOf(furthest) > shownKeys.indexOf(lastSeen.value)) lastSeen.value = furthest
    }

    /** Prepares rows until cancelled. The screen runs it only while it is visible, so nothing runs behind it. */
    suspend fun prepareWhileShown() {
        preparer.newVisit()
        withContext(Dispatchers.Default) {
            combine(
                snapshot.filterNotNull(),
                top.filterNotNull(),
                store.subscribeRows(),
                // What the user has seen, and whether they wait at the end
                combine(lastSeen, atEnd) { _, _ -> },
                enabled.changes(),
            ) { snapshot, content, stored, _, _ -> Triple(snapshot, content, stored) }
                .conflate()
                .collect { (snapshot, content, stored) ->
                    try {
                        val more = preparer.prepare(
                            candidates = snapshot.sendable,
                            hidden = hiddenForYou(stored),
                            seed = uiPreferences.homeForYouSeed.get(),
                            lastSeen = { shownKeys.indexOf(lastSeen.value) },
                            onScreen = { onScreen },
                            atEnd = { atEnd.value },
                        ) { saved -> ready(snapshot, saved, stored, content).map { it.key } }
                        mutableState.update { it.copy(more = more) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to prepare For you rows" }
                        mutableState.update { it.copy(more = false) }
                    } finally {
                        mutableState.update { it.copy(preparing = false) }
                    }
                }
        }
    }

    /** A new order, and another visit's worth of requests. */
    fun refresh() {
        viewModelScope.launchIO {
            val current = snapshot.value ?: return@launchIO
            val seed = System.currentTimeMillis()
            uiPreferences.homeForYouSeed.set(seed)
            // Nothing is held back from a new order
            shownKeys = emptyList()
            lastSeen.value = null
            preparer.reorder(current.candidates, seed)
            visits.update { it + 1 }
        }
    }

    fun hide(row: HomeRow) {
        viewModelScope.launchNonCancellable {
            store.remove(row.spec)
        }
    }

    fun showHidden() {
        viewModelScope.launchNonCancellable {
            store.showHiddenForYou()
        }
    }
}
