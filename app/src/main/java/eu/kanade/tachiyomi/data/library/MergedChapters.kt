package eu.kanade.tachiyomi.data.library

import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode

/*
 * One chapter list for merged entries.
 * dedupeByPriority is adapted from Komikku's GetMergedChaptersByMangaId
 * (https://github.com/komikku-app/komikku, Apache-2.0).
 */
object MergedChapters {

    // KMK --> the modes of Komikku's merged entries
    const val DEDUPE_PRIORITY = 0
    const val DEDUPE_NONE = 1
    const val DEDUPE_MOST_ITEMS = 2
    const val DEDUPE_HIGHEST_NUMBER = 3
    // KMK <--

    /** [primaryId]'s chapters plus those of the entries merged into it, without duplicates. */
    suspend fun load(
        primaryId: Long,
        primaryChapters: List<Chapter>,
        mergedIds: List<Long>,
        mode: Int = MergedEntryStore.dedupeMode(isManga = true, primaryId),
        chaptersOf: suspend (Long) -> List<Chapter>,
    ): List<Chapter> {
        if (mergedIds.isEmpty()) return primaryChapters
        val all = primaryChapters + mergedIds.flatMap { chaptersOf(it) }
        return dedupeByPriority(all, listOf(primaryId) + mergedIds, mode)
    }

    /**
     * Keeps one chapter per number, taken from the earliest entry in [priority] that has it. Extra chapters
     * slot in after their neighbours, and [Chapter.sourceOrder] is renumbered to match.
     */
    fun dedupeByPriority(
        chapters: List<Chapter>,
        priority: List<Long>,
        mode: Int = DEDUPE_PRIORITY,
    ): List<Chapter> =
        dedupe(chapters, priority, mode, { it.mangaId }, { it.chapterNumber }, { it.sourceOrder })
            .mapIndexed { i, chapter -> chapter.copy(sourceOrder = i.toLong()) }

    /** The same for the episodes of merged video entries. */
    suspend fun loadEpisodes(
        primaryId: Long,
        primaryEpisodes: List<Episode>,
        mergedIds: List<Long>,
        mode: Int = MergedEntryStore.dedupeMode(isManga = false, primaryId),
        episodesOf: suspend (Long) -> List<Episode>,
    ): List<Episode> {
        if (mergedIds.isEmpty()) return primaryEpisodes
        val all = primaryEpisodes + mergedIds.flatMap { episodesOf(it) }
        return dedupe(all, listOf(primaryId) + mergedIds, mode, {
            it.animeId
        }, { it.episodeNumber }, { it.sourceOrder })
            .mapIndexed { i, episode -> episode.copy(sourceOrder = i.toLong()) }
    }

    /** A negative number means the number couldn't be read; those items are never treated as duplicates. */
    private fun <T> dedupe(
        items: List<T>,
        priority: List<Long>,
        mode: Int,
        owner: (T) -> Long,
        number: (T) -> Double,
        order: (T) -> Long,
    ): List<T> {
        val result = mutableListOf<T>()
        items.groupBy(owner)
            .entries
            .sortedBy { (id) -> priority.indexOf(id).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            // KMK --> a stable sort, so priority still decides ties
            .sortedByDescending { (_, own) ->
                when (mode) {
                    DEDUPE_MOST_ITEMS -> own.size.toDouble()
                    DEDUPE_HIGHEST_NUMBER -> own.maxOf(number)
                    else -> 0.0
                }
            }
            // KMK <--
            .forEach { (id, own) ->
                var index = -1
                own.sortedBy(order).forEach { item ->
                    val existing = if (mode != DEDUPE_NONE && number(item) >= 0) {
                        // several items with one number from the same entry are all kept
                        result.indexOfFirst { number(it) == number(item) && owner(it) != id }
                    } else {
                        -1
                    }
                    if (existing == -1) {
                        result.add(index + 1, item)
                        index += 1
                    } else {
                        index = existing
                    }
                }
            }
        return result
    }
}
