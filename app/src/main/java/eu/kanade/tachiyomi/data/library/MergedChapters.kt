package eu.kanade.tachiyomi.data.library

import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode

/*
 * One chapter list for merged entries.
 * dedupeByPriority is adapted from Komikku's GetMergedChaptersByMangaId
 * (https://github.com/komikku-app/komikku, Apache-2.0).
 */
object MergedChapters {

    /** [primaryId]'s chapters plus those of the entries merged into it, without duplicates. */
    suspend fun load(
        primaryId: Long,
        primaryChapters: List<Chapter>,
        mergedIds: List<Long>,
        chaptersOf: suspend (Long) -> List<Chapter>,
    ): List<Chapter> {
        if (mergedIds.isEmpty()) return primaryChapters
        val all = primaryChapters + mergedIds.flatMap { chaptersOf(it) }
        return dedupeByPriority(all, listOf(primaryId) + mergedIds)
    }

    /**
     * Keeps one chapter per number, taken from the earliest entry in [priority] that has it. Extra chapters
     * slot in after their neighbours, and [Chapter.sourceOrder] is renumbered to match.
     */
    fun dedupeByPriority(chapters: List<Chapter>, priority: List<Long>): List<Chapter> =
        dedupe(chapters, priority, { it.mangaId }, { it.chapterNumber }, { it.sourceOrder })
            .mapIndexed { i, chapter -> chapter.copy(sourceOrder = i.toLong()) }

    /** The same for the episodes of merged video entries. */
    suspend fun loadEpisodes(
        primaryId: Long,
        primaryEpisodes: List<Episode>,
        mergedIds: List<Long>,
        episodesOf: suspend (Long) -> List<Episode>,
    ): List<Episode> {
        if (mergedIds.isEmpty()) return primaryEpisodes
        val all = primaryEpisodes + mergedIds.flatMap { episodesOf(it) }
        return dedupe(all, listOf(primaryId) + mergedIds, { it.animeId }, { it.episodeNumber }, { it.sourceOrder })
            .mapIndexed { i, episode -> episode.copy(sourceOrder = i.toLong()) }
    }

    /** A negative number means the number couldn't be read; those items are never treated as duplicates. */
    private fun <T> dedupe(
        items: List<T>,
        priority: List<Long>,
        owner: (T) -> Long,
        number: (T) -> Double,
        order: (T) -> Long,
    ): List<T> {
        val result = mutableListOf<T>()
        items.groupBy(owner)
            .entries
            .sortedBy { (id) -> priority.indexOf(id).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .forEach { (id, own) ->
                var index = -1
                own.sortedBy(order).forEach { item ->
                    val existing = if (number(item) >= 0) {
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
