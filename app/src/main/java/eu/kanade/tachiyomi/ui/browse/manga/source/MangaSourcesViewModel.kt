package eu.kanade.tachiyomi.ui.browse.manga.source

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.category.SourceCategories
import eu.kanade.domain.source.category.inCategories
import eu.kanade.domain.source.isNsfw
import eu.kanade.domain.source.isNsfwVisible
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.manga.interactor.ToggleExcludeFromMangaDataSaver
import eu.kanade.domain.source.manga.interactor.ToggleMangaSource
import eu.kanade.domain.source.manga.interactor.ToggleMangaSourcePin
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.source.service.SourcePreferences.DataSaver
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.util.system.LAST_USED_KEY
import eu.kanade.tachiyomi.util.system.PINNED_KEY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.manga.model.Pin
import tachiyomi.domain.source.manga.model.Source
import java.util.TreeMap
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MangaSourcesViewModel(
    private val preferences: BasePreferences,
    private val sourcePreferences: SourcePreferences,
    uiPreferences: UiPreferences,
    private val extensionManager: MangaExtensionManager,
    private val getEnabledSources: GetEnabledMangaSources,
    private val sourceCategories: SourceCategories,
    private val toggleSource: ToggleMangaSource,
    private val toggleSourcePin: ToggleMangaSourcePin,
    // SY -->
    private val toggleExcludeFromMangaDataSaver: ToggleExcludeFromMangaDataSaver,
    // SY <--
) : ViewModel() {

    private val _events = Channel<Event>(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    private val dialog = MutableStateFlow<Dialog?>(null)

    // KMK -->
    val hideNsfw by sourcePreferences.hideNsfwSource.asState(viewModelScope)

    // SY -->
    val useNewSourceNavigation by uiPreferences.useNewSourceNavigation.asState(viewModelScope)
    // SY <--

    fun toggleHideNsfw() {
        sourcePreferences.hideNsfwSource.toggle()
    }
    // KMK <--

    private val enabledSources = getEnabledSources.subscribe()
        .catch {
            logcat(LogPriority.ERROR, it)
            _events.send(Event.FailedFetchingSources)
            emit(emptyList())
        }
        // KMK -->
        .let { sources ->
            combine(
                sources,
                sourcePreferences.hideNsfwSource.changes(),
                extensionManager.loadedExtensionsFlow,
                // SY -->
                combine(
                    sourceCategories.ofMangaSources(),
                    sourcePreferences.sourcesTabCategoriesFilter.changes(),
                ) { categories, filter -> categories to filter },
                // SY <--
            ) { list, hideNsfw, loadedExtensions, (categories, filterCategorized) ->
                val nsfwSourceIds = loadedExtensions
                    .filter { it.contentWarning.isNsfw() }
                    .flatMapTo(HashSet()) { ext -> ext.sources.map { it.id } }
                list.filter {
                    isNsfwVisible(it.id in nsfwSourceIds, hideNsfw)
                }.inCategories(categories, hideFromLanguage = filterCategorized)
            }
        }
        // KMK <--
        .map(::toSourceUiModels)

    val state: StateFlow<State> = combine(
        enabledSources,
        dialog,
        sourcePreferences.dataSaver.changes(),
        sourceCategories.names(),
    ) { items, dialog, dataSaver, categories ->
        State(
            categories = categories,
            dialog = dialog,
            isLoading = false,
            items = items,
            dataSaverEnabled = dataSaver != DataSaver.NONE,
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), State())

    private fun toSourceUiModels(sources: List<Source>): List<MangaSourceUiModel> {
        val map = TreeMap<String, MutableList<Source>> { d1, d2 ->
            // Sources without a lang defined will be placed at the end
            when {
                d1 == LAST_USED_KEY && d2 != LAST_USED_KEY -> -1
                d2 == LAST_USED_KEY && d1 != LAST_USED_KEY -> 1
                d1 == PINNED_KEY && d2 != PINNED_KEY -> -1
                d2 == PINNED_KEY && d1 != PINNED_KEY -> 1
                d1.startsWith(CATEGORY_KEY_PREFIX) && !d2.startsWith(CATEGORY_KEY_PREFIX) -> -1
                d2.startsWith(CATEGORY_KEY_PREFIX) && !d1.startsWith(CATEGORY_KEY_PREFIX) -> 1
                d1 == "" && d2 != "" -> 1
                d2 == "" && d1 != "" -> -1
                else -> d1.compareTo(d2)
            }
        }
        val byLang = sources.groupByTo(map) {
            when {
                it.isUsedLast -> LAST_USED_KEY
                Pin.Actual in it.pin -> PINNED_KEY
                it.category != null -> CATEGORY_KEY_PREFIX + it.category
                else -> it.lang
            }
        }

        return buildList {
            var hasDownloads = false
            for ((language, sourcesForLanguage) in byLang) {
                val isCategory = language.startsWith(CATEGORY_KEY_PREFIX)
                add(MangaSourceUiModel.Header(language.removePrefix(CATEGORY_KEY_PREFIX), isCategory))
                sourcesForLanguage.forEach { add(MangaSourceUiModel.Item(it)) }
                if (language == "other") {
                    add(MangaSourceUiModel.Downloads)
                    hasDownloads = true
                }
            }
            if (!hasDownloads) {
                add(MangaSourceUiModel.Header("other"))
                add(MangaSourceUiModel.Downloads)
            }
        }
    }

    fun toggleSource(source: Source) {
        toggleSource.await(source)
    }

    fun togglePin(source: Source) {
        toggleSourcePin.await(source)
    }

    // SY -->
    fun toggleExcludeFromMangaDataSaver(source: Source) {
        toggleExcludeFromMangaDataSaver.await(source)
    }
    // SY <--

    fun showSourceDialog(source: Source) {
        dialog.update { Dialog(source) }
    }

    fun showCategoriesDialog(source: Source) {
        dialog.update { Dialog(source, pickingCategories = true) }
    }

    fun setCategories(source: Source, categories: Set<String>) {
        sourceCategories.assignMangaSource(source.id, categories)
    }

    fun closeDialog() {
        dialog.update { null }
    }

    sealed interface Event {
        data object FailedFetchingSources : Event
    }

    data class Dialog(val source: Source, val pickingCategories: Boolean = false)

    @Immutable
    data class State(
        val dialog: Dialog? = null,
        val isLoading: Boolean = true,
        val items: List<MangaSourceUiModel> = listOf(),
        // SY -->
        val dataSaverEnabled: Boolean = false,
        // SY <--
        val categories: List<String> = emptyList(),
    ) {
        val isEmpty = items.none { it is MangaSourceUiModel.Item }
    }

    private companion object {
        const val CATEGORY_KEY_PREFIX = "category-"
    }
}
