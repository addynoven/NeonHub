package tachiyomi.domain.updates.model

import tachiyomi.core.common.preference.TriState

// KMK -->

/** The Downloaded, Unread and Started filters of the Updates filter sheet, from Komikku. */
data class UpdatesStateFilters(
    val downloaded: TriState = TriState.DISABLED,
    val unread: TriState = TriState.DISABLED,
    val started: TriState = TriState.DISABLED,
) {
    val activeCount: Int
        get() = listOf(downloaded, unread, started).count { it != TriState.DISABLED }

    /** Whether the list is filtered at all, counting [moreFilters] of the filter sheet; tints the filter icon. */
    fun isFiltering(moreFilters: Int): Boolean = activeCount + moreFilters > 0

    /** What [chip] shows. "All" is on only while none of the three filters is. */
    fun chipState(chip: UpdatesQuickFilter): TriState = when (chip) {
        UpdatesQuickFilter.ALL -> if (activeCount == 0) TriState.ENABLED_IS else TriState.DISABLED
        UpdatesQuickFilter.UNSEEN -> unread
        UpdatesQuickFilter.STARTED -> started
        UpdatesQuickFilter.DOWNLOADED -> downloaded
    }

    /**
     * Whether an update passes every filter. As in Komikku, "started" means partly read or watched, so a finished
     * item is neither started nor not started.
     *
     * @param hasProgress the update has some progress, whether or not it is finished.
     */
    fun matches(seen: Boolean, hasProgress: Boolean, isDownloaded: Boolean): Boolean {
        val startedPasses = when (started) {
            TriState.DISABLED -> true
            TriState.ENABLED_IS -> !seen && hasProgress
            TriState.ENABLED_NOT -> !seen && !hasProgress
        }
        return startedPasses && unread.passes(!seen) && downloaded.passes(isDownloaded)
    }

    private fun TriState.passes(value: Boolean): Boolean = when (this) {
        TriState.DISABLED -> true
        TriState.ENABLED_IS -> value
        TriState.ENABLED_NOT -> !value
    }

    companion object {
        /** The filters a tap on [chip] leaves on: that one alone, or none for "All". */
        fun of(chip: UpdatesQuickFilter) = UpdatesStateFilters(
            downloaded = chip.stateFor(UpdatesQuickFilter.DOWNLOADED),
            unread = chip.stateFor(UpdatesQuickFilter.UNSEEN),
            started = chip.stateFor(UpdatesQuickFilter.STARTED),
        )

        private fun UpdatesQuickFilter.stateFor(filter: UpdatesQuickFilter): TriState =
            if (this == filter) TriState.ENABLED_IS else TriState.DISABLED
    }
}
// KMK <--
