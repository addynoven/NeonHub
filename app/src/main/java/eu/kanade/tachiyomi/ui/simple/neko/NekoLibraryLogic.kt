package eu.kanade.tachiyomi.ui.simple.neko

import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import kotlin.random.Random

/** An entry is told apart by its type and id: a manga and an anime can share the same id. */
internal val NekoLibraryRow.isAnime: Boolean get() = animeCover != null

/** The grid key of an entry. Same rule as [distinctEntries], so a key never repeats. */
internal val NekoLibraryRow.gridKey: String get() = "$isAnime-$id"

/** The repository returns one row per category; keep a single row per entry. */
internal fun List<NekoLibraryRow>.distinctEntries(): List<NekoLibraryRow> = distinctBy { it.isAnime to it.id }

/** The filter switches of the library sheet that Simple applies. */
internal data class NekoSheetFilters(
    val downloaded: TriState = TriState.DISABLED,
    val unread: TriState = TriState.DISABLED,
    val started: TriState = TriState.DISABLED,
    val bookmarked: TriState = TriState.DISABLED,
    val completed: TriState = TriState.DISABLED,
)

private fun TriState.accepts(value: Boolean): Boolean = when (this) {
    TriState.DISABLED -> true
    TriState.ENABLED_IS -> value
    TriState.ENABLED_NOT -> !value
}

internal fun NekoSheetFilters.matches(row: NekoLibraryRow): Boolean =
    downloaded.accepts(row.downloads > 0) &&
        unread.accepts(row.unread > 0) &&
        started.accepts(row.read > 0) &&
        bookmarked.accepts(row.hasBookmarks) &&
        completed.accepts(row.completed)

/** Orders entries the way the sheet's sort tab asks. Types Simple has no data for fall back to A-Z. */
internal fun List<NekoLibraryRow>.sortedForLibrary(sort: MangaLibrarySort, randomSeed: Int): List<NekoLibraryRow> {
    if (sort.type == MangaLibrarySort.Type.Random) return shuffled(Random(randomSeed))
    val byTitle = compareBy<NekoLibraryRow, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
    val ascending: Comparator<NekoLibraryRow> = when (sort.type) {
        MangaLibrarySort.Type.LastRead -> compareBy<NekoLibraryRow> { it.lastRead }
        MangaLibrarySort.Type.LastUpdate -> compareBy<NekoLibraryRow> { it.lastUpdate }
        MangaLibrarySort.Type.UnreadCount -> compareBy<NekoLibraryRow> { it.unread }
        MangaLibrarySort.Type.TotalChapters -> compareBy<NekoLibraryRow> { it.total }
        MangaLibrarySort.Type.LatestChapter -> compareBy<NekoLibraryRow> { it.latestUpload }
        MangaLibrarySort.Type.ChapterFetchDate -> compareBy<NekoLibraryRow> { it.fetchedAt }
        MangaLibrarySort.Type.DateAdded -> compareBy<NekoLibraryRow> { it.dateAdded }
        else -> byTitle
    }
    val comparator = (if (sort.isAscending) ascending else ascending.reversed()).then(byTitle)
    return sortedWith(comparator)
}

/**
 * The heading above a group of entries when grouping by category. One group alone needs no heading, and
 * entries without a category are called "Library" ([uncategorized]) rather than looking like a setting.
 */
internal fun groupHeading(name: String, groupCount: Int, uncategorized: String): String? = when {
    groupCount <= 1 -> null
    name.isBlank() -> uncategorized
    else -> name
}
