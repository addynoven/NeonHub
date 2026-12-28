package mihon.feature.upcoming.anime

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.components.calendar.firstDayOfWeekOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import mihon.domain.upcoming.anime.interactor.GetUpcomingAnime
import mihon.domain.upcoming.anime.interactor.GetUpdatingAnime
import mihon.domain.upcoming.anime.model.UpcomingAnime
import mihon.feature.upcoming.UpcomingList
import mihon.feature.upcoming.UpcomingUiModel
import mihon.feature.upcoming.buildUpcomingList
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.upcoming.service.UpcomingPreferences
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class UpcomingAnimeViewModel(
    private val getUpcomingAnime: GetUpcomingAnime,
    // KMK -->
    private val getUpdatingAnime: GetUpdatingAnime,
    libraryPreferences: LibraryPreferences,
    // KMK <--
    val getCategories: GetAnimeCategories,
    val upcomingPreferences: UpcomingPreferences,
) : ViewModel() {

    val excludedCategories = upcomingPreferences.animeFilterExcludedCategories
    val includedCategories = upcomingPreferences.animeFilterIncludedCategories

    private val selectedYearMonth = MutableStateFlow(
        value = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .yearMonth,
    )

    private val firstDayOfWeek = firstDayOfWeekOf(Locale.getDefault())

    private val dialog = MutableStateFlow<Dialog?>(null)

    private val hasActiveFilters = getUpcomingItemPreferenceFlow()
        .map { prefs ->
            listOf(
                prefs.filterIncludedCategories,
                prefs.filterExcludedCategories,
            )
                .any { it.isNotEmpty() }
        }
        .distinctUntilChanged()

    // KMK --> "To be updated" is only offered while updates follow the predicted release dates, as in Komikku
    private val canShowUpdating =
        ENTRY_OUTSIDE_RELEASE_PERIOD in libraryPreferences.autoUpdateMangaRestrictions.get()
    private val isShowingUpdating = MutableStateFlow(false)
    // KMK <--

    private val upcoming = combine(getUpcomingItemPreferenceFlow(), isShowingUpdating, ::Pair)
        .distinctUntilChanged()
        .flatMapLatest { (prefs, showUpdating) ->
            // KMK -->
            val releases = if (showUpdating) {
                flow { emit(getUpdatingAnime.await()) }
            } else {
                getUpcomingAnime.subscribe(
                    excludedCategories = prefs.filterExcludedCategories,
                    includedCategories = prefs.filterIncludedCategories,
                )
            }
            // KMK <--
            releases
                .distinctUntilChanged()
                .map { items -> buildUpcomingList(items, UpcomingAnime::releaseDate, firstDayOfWeek) }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), UpcomingList())

    val state: StateFlow<State> = combine(
        upcoming,
        selectedYearMonth,
        dialog,
        hasActiveFilters,
        isShowingUpdating,
    ) { upcoming, selectedYearMonth, dialog, hasActiveFilters, showUpdating ->
        State(
            selectedYearMonth = selectedYearMonth,
            items = upcoming.items,
            events = upcoming.events,
            headerIndexes = upcoming.headerIndexes,
            hasActiveFilters = hasActiveFilters,
            dialog = dialog,
            canShowUpdating = canShowUpdating,
            isShowingUpdating = showUpdating,
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5.seconds),
            State(selectedYearMonth = selectedYearMonth.value),
        )

    fun setSelectedYearMonth(yearMonth: YearMonth) {
        selectedYearMonth.update { yearMonth }
    }

    private fun getUpcomingItemPreferenceFlow(): Flow<ItemPreferences> {
        return combine(
            upcomingPreferences.animeFilterExcludedCategories.changes(),
            upcomingPreferences.animeFilterIncludedCategories.changes(),
        ) { excluded, included ->
            ItemPreferences(
                filterExcludedCategories = excluded,
                filterIncludedCategories = included,
            )
        }
    }

    // KMK -->
    fun toggleUpdating() {
        isShowingUpdating.update { !it }
    }
    // KMK <--

    fun resetDialog() {
        dialog.update { null }
    }

    fun showFilterDialog() {
        dialog.update { Dialog.FilterSheet }
    }

    fun cycleCategory(category: Category) {
        when (category.id) {
            in includedCategories.get() -> {
                includedCategories.getAndSet { it - category.id }
                excludedCategories.getAndSet { it + category.id }
            }

            in excludedCategories.get() -> excludedCategories.getAndSet { it - category.id }

            else -> includedCategories.getAndSet { it + category.id }
        }
    }

    @Immutable
    private data class ItemPreferences(
        val filterExcludedCategories: List<Long>,
        val filterIncludedCategories: List<Long>,
    )

    data class State(
        val selectedYearMonth: YearMonth,
        val items: List<UpcomingUiModel<UpcomingAnime>> = listOf(),
        val events: Map<LocalDate, Int> = mapOf(),
        val headerIndexes: Map<LocalDate, Int> = mapOf(),
        val hasActiveFilters: Boolean = false,
        val dialog: Dialog? = null,
        // KMK -->
        val canShowUpdating: Boolean = false,
        val isShowingUpdating: Boolean = false,
        // KMK <--
    )

    sealed interface Dialog {
        data object FilterSheet : Dialog
    }
}
