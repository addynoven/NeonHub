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
}
// KMK <--
