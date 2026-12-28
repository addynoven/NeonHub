package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.FeedSavedSearchUpdate

/*
 * All feeds live in one table with one feed_order column, whatever the source is. The kind is not stored: it
 * follows from the source, so existing feeds need no migration.
 */

/**
 * Which Feed chip a source belongs to. A source that is not installed goes by what was remembered of it, and
 * one nothing is known about stays on Watch, so it can still be seen and deleted.
 */
fun feedMediaOf(
    sourceId: Long,
    animeInstalled: Boolean,
    mangaInstalled: Boolean,
    novelInstalled: Boolean,
    animeRemembered: Boolean = false,
    mangaRemembered: Boolean = false,
): BrowseMedia = when {
    animeInstalled -> BrowseMedia.Watch
    novelInstalled || LnReaderNovelSource.isLnReaderId(sourceId) -> BrowseMedia.Novels
    mangaInstalled -> BrowseMedia.Read
    animeRemembered -> BrowseMedia.Watch
    mangaRemembered -> BrowseMedia.Read
    else -> BrowseMedia.Watch
}

/** The limit counts the feeds of one kind (or of one source on its own page), never all of them together. */
fun isFeedFull(count: Int): Boolean = count >= MAX_FEED_ITEMS

/**
 * [all] with the ids in [kindOrder] rearranged into that order. They only trade places among themselves, so
 * the feeds of the other kinds keep their positions.
 */
fun reorderWithinKind(all: List<Long>, kindOrder: List<Long>): List<Long> {
    val present = all.toSet()
    val ordered = kindOrder.filter { it in present }
    val moved = ordered.toSet()
    val next = ordered.iterator()
    return all.map { if (it in moved) next.next() else it }
}

/** Moves [id] by [delta] places among the ids of its kind. */
fun moveWithinKind(all: List<Long>, kind: Set<Long>, id: Long, delta: Int): List<Long> {
    val shown = all.filter { it in kind }.toMutableList()
    val from = shown.indexOf(id)
    val to = from + delta
    if (from == -1 || to !in shown.indices) return all
    shown[from] = shown[to].also { shown[to] = shown[from] }
    return reorderWithinKind(all, shown)
}

/** The rows to write so that every feed's feed_order is its position in [order]. */
fun feedOrderUpdates(current: List<FeedSavedSearch>, order: List<Long>): List<FeedSavedSearchUpdate> {
    val currentOrder = current.associate { it.id to it.feedOrder }
    return order.mapIndexedNotNull { index, id ->
        if (currentOrder[id] == index.toLong()) null else FeedSavedSearchUpdate(id = id, feedOrder = index.toLong())
    }
}
