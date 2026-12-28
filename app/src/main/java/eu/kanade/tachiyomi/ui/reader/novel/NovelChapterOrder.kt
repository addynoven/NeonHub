package eu.kanade.tachiyomi.ui.reader.novel

import eu.kanade.tachiyomi.util.chapter.removeDuplicates
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter

/*
 * Which chapters the novel reader moves through, and which it deletes once read. The rules are the manga
 * reader's (ReaderViewModel.chapterList).
 */

data class NovelSkipSettings(val skipRead: Boolean, val skipFiltered: Boolean, val skipDupe: Boolean)

/**
 * The chapters that next and previous stop at. [selected], the one being opened, is always one of them.
 *
 * @param allowed chapters whose scanlator isn't hidden.
 */
fun novelReadingIds(
    chapters: List<Chapter>,
    selected: Chapter,
    novel: Manga,
    settings: NovelSkipSettings,
    allowed: Set<Long>,
    downloadedOnly: Boolean,
    isDownloaded: (Chapter) -> Boolean,
): Set<Long> {
    val kept = chapters.filter { chapter ->
        when {
            chapter.id == selected.id -> true
            chapter.id !in allowed -> false
            settings.skipRead && chapter.read -> false
            settings.skipFiltered && isFilteredOut(chapter, novel, isDownloaded) -> false
            downloadedOnly && !isDownloaded(chapter) -> false
            else -> true
        }
    }
    if (!settings.skipDupe) return kept.mapTo(mutableSetOf()) { it.id }

    // Chapters whose number couldn't be read are never duplicates of each other
    val (numbered, rest) = kept.partition { it.isRecognizedNumber }
    return (numbered.removeDuplicates(selected) + rest).mapTo(mutableSetOf()) { it.id }
}

private fun isFilteredOut(chapter: Chapter, novel: Manga, isDownloaded: (Chapter) -> Boolean): Boolean =
    (novel.unreadFilterRaw == Manga.CHAPTER_SHOW_READ && !chapter.read) ||
        (novel.unreadFilterRaw == Manga.CHAPTER_SHOW_UNREAD && chapter.read) ||
        (novel.downloadedFilterRaw == Manga.CHAPTER_SHOW_DOWNLOADED && !isDownloaded(chapter)) ||
        (novel.downloadedFilterRaw == Manga.CHAPTER_SHOW_NOT_DOWNLOADED && isDownloaded(chapter)) ||
        (novel.bookmarkedFilterRaw == Manga.CHAPTER_SHOW_BOOKMARKED && !chapter.bookmark) ||
        (novel.bookmarkedFilterRaw == Manga.CHAPTER_SHOW_NOT_BOOKMARKED && chapter.bookmark)

/** The index of the next chapter to read from [current] in that direction, or -1 when there is none. */
fun novelNeighbour(
    chapters: List<Chapter>,
    readingIds: Set<Long>,
    current: Int,
    forward: Boolean,
    skipDupe: Boolean,
): Int {
    val from = chapters.getOrNull(current) ?: return -1
    val range = if (forward) current + 1..chapters.lastIndex else current - 1 downTo 0
    return range.firstOrNull { index ->
        val chapter = chapters[index]
        chapter.id in readingIds &&
            !(skipDupe && chapter.isRecognizedNumber && chapter.chapterNumber == from.chapterNumber)
    } ?: -1
}

/** The read chapter to delete once [current] is finished, [slots] chapters behind it. */
fun novelChapterToDelete(
    chapters: List<Chapter>,
    readingIds: Set<Long>,
    current: Chapter,
    slots: Int,
    finished: Set<Long>,
): Chapter? {
    if (slots < 0) return null
    val reading = chapters.filter { it.id in readingIds || it.id == current.id }
    val position = reading.indexOfFirst { it.id == current.id }
    if (position < 0) return null
    return reading.getOrNull(position - slots)?.takeIf { it.read || it.id in finished }
}
