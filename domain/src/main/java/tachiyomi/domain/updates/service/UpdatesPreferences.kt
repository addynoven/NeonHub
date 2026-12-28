package tachiyomi.domain.updates.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.preference.getLongArray
import tachiyomi.domain.updates.model.UpdatesQuickFilter
import tachiyomi.domain.updates.model.UpdatesStateFilters

@Inject
@SingleIn(AppScope::class)
class UpdatesPreferences(
    preferenceStore: PreferenceStore,
) {

    // KMK -->
    val filterDownloaded: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_downloaded", TriState.DISABLED)

    val filterUnread: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_unread", TriState.DISABLED)

    val filterStarted: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_started", TriState.DISABLED)

    val animeFilterDownloaded: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_anime_downloaded", TriState.DISABLED)

    val animeFilterUnread: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_anime_unread", TriState.DISABLED)

    val animeFilterStarted: Preference<TriState> =
        preferenceStore.getEnum("pref_filter_updates_anime_started", TriState.DISABLED)

    val usePanoramaCover: Preference<Boolean> =
        preferenceStore.getBoolean("pref_updates_history_screen_use_panorama_cover", false)
    // KMK <--

    val filterBookmarked: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_updates_bookmarked",
        TriState.DISABLED,
    )

    val filterExcludedScanlators: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_filter_updates_hide_excluded_scanlators",
        false,
    )

    val filterIncludedCategories: Preference<List<Long>> = preferenceStore.getLongArray(
        "pref_filter_updates_included_categories",
        emptyList(),
    )

    val filterExcludedCategories: Preference<List<Long>> = preferenceStore.getLongArray(
        "pref_filter_updates_excluded_categories",
        emptyList(),
    )

    val animeFilterBookmarked: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_updates_anime_bookmarked",
        TriState.DISABLED,
    )

    val animeFilterFillermarked: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_updates_anime_fillermarked",
        TriState.DISABLED,
    )

    val animeQuickFilter: Preference<UpdatesQuickFilter> = preferenceStore.getEnum(
        "pref_updates_anime_quick_filter",
        UpdatesQuickFilter.ALL,
    )

    val mangaQuickFilter: Preference<UpdatesQuickFilter> = preferenceStore.getEnum(
        "pref_updates_manga_quick_filter",
        UpdatesQuickFilter.ALL,
    )

    /** Columns of the updates grid in portrait; 0 fits as many 120 dp cells as the width allows. */
    val gridPortraitColumns: Preference<Int> = preferenceStore.getInt("pref_updates_grid_portrait_columns", 0)

    /** Columns of the updates grid in landscape; 0 fits as many 120 dp cells as the width allows. */
    val gridLandscapeColumns: Preference<Int> = preferenceStore.getInt("pref_updates_grid_landscape_columns", 0)

    // KMK --> the chips above the list and the filter sheet share the three tri-state filters
    fun applyMangaQuickFilter(chip: UpdatesQuickFilter) {
        apply(UpdatesStateFilters.of(chip), filterDownloaded, filterUnread, filterStarted)
    }

    fun applyAnimeQuickFilter(chip: UpdatesQuickFilter) {
        apply(UpdatesStateFilters.of(chip), animeFilterDownloaded, animeFilterUnread, animeFilterStarted)
    }

    /** Moves a chip stored on its own, by an older version or its backup, into the shared filters. */
    fun adoptStoredQuickFilters() {
        adopt(mangaQuickFilter, ::applyMangaQuickFilter)
        adopt(animeQuickFilter, ::applyAnimeQuickFilter)
    }

    private fun adopt(stored: Preference<UpdatesQuickFilter>, apply: (UpdatesQuickFilter) -> Unit) {
        val chip = stored.get()
        if (chip == UpdatesQuickFilter.ALL) return
        apply(chip)
        stored.delete()
    }

    private fun apply(
        filters: UpdatesStateFilters,
        downloaded: Preference<TriState>,
        unread: Preference<TriState>,
        started: Preference<TriState>,
    ) {
        downloaded.set(filters.downloaded)
        unread.set(filters.unread)
        started.set(filters.started)
    }
    // KMK <--
}
