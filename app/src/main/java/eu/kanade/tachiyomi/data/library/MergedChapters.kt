package eu.kanade.tachiyomi.data.library

import tachiyomi.domain.items.chapter.model.Chapter

/*
 * One chapter list for merged manga entries.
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
    fun dedupeByPriority(chapters: List<Chapter>, priority: List<Long>): List<Chapter> {
        val result = mutableListOf<Chapter>()
        chapters.groupBy { it.mangaId }
            .entries
            .sortedBy { (mangaId) -> priority.indexOf(mangaId).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .forEach { (_, ownChapters) ->
                var index = -1
                ownChapters.sortedBy { it.sourceOrder }.forEach { chapter ->
                    val existing = if (chapter.isRecognizedNumber) {
                        result.indexOfFirst {
                            it.isRecognizedNumber &&
                                it.chapterNumber == chapter.chapterNumber &&
                                // several chapters with one number from the same entry are all kept
                                it.mangaId != chapter.mangaId
                        }
                    } else {
                        -1
                    }
                    if (existing == -1) {
                        result.add(index + 1, chapter)
                        index += 1
                    } else {
                        index = existing
                    }
                }
            }
        return result.mapIndexed { i, chapter -> chapter.copy(sourceOrder = i.toLong()) }
    }
}
