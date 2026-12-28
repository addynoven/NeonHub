package eu.kanade.tachiyomi.data.library

import tachiyomi.presentation.core.icons.FlagEmoji

// KMK -->
object LibrarySelectionLogic {

    /** [additions] are merged into [primaryId]; [absorbed] are the old merges that have to be dropped. */
    data class MergePlan(
        val primaryId: Long,
        val additions: List<Long>,
        val absorbed: List<Pair<Long, Long>>,
    )

    /**
     * Merges every selected entry into the first one. Entries already merged into a selected entry move
     * along with it, since [MergedEntryStore] is only one level deep.
     */
    fun planMerge(selected: List<Long>, mergedIdsOf: (Long) -> List<Long>): MergePlan? {
        val ids = selected.distinct()
        if (ids.size < 2) return null
        val primary = ids.first()
        val absorbed = ids.drop(1).flatMap { id -> mergedIdsOf(id).map { id to it } }
        val existing = mergedIdsOf(primary).toSet()
        val additions = ids.drop(1)
            .flatMap { id -> listOf(id) + mergedIdsOf(id) }
            .distinct()
            .filter { it != primary && it !in existing }
        return MergePlan(primary, additions, absorbed)
    }

    /** Komikku hides empty categories while searching or filtering, unless asked to keep them. */
    fun <K, V> visibleCategories(
        library: Map<K, List<V>>,
        showEmpty: Boolean,
        narrowed: Boolean,
    ): Map<K, List<V>> {
        if (showEmpty || !narrowed) return library
        // With nothing left at all the categories stay, so there is still a page to show
        return library.filterValues { it.isNotEmpty() }.ifEmpty { library }
    }

    fun languageBadge(lang: String, useIcon: Boolean): String =
        if (useIcon && lang.isNotEmpty()) FlagEmoji.getEmojiLangFlag(lang) else lang
}
// KMK <--
