package eu.kanade.domain.recents

import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import eu.kanade.tachiyomi.util.lang.toLocalDate
import kotlinx.datetime.LocalDate

/** One update or history entry. [id] is the episode, chapter or history id, unique only within a [kind]. */
data class RecentsKey(val kind: RecentsKind, val id: Long)

/** An update or a history entry of any kind, with what is needed to order, group and search it. */
data class RecentsItem<out T>(
    val key: RecentsKey,
    val titleId: Long,
    val title: String,
    val time: Long,
    val value: T,
)

/** Everything of one title on one day, newest first. */
data class RecentsRow<out T>(val items: List<RecentsItem<T>>) {
    val latest: RecentsItem<T> get() = items.first()
    val kind: RecentsKind get() = latest.key.kind
    val keys: List<RecentsKey> get() = items.map { it.key }
}

data class RecentsDay<out T>(val date: LocalDate, val rows: List<RecentsRow<T>>)

/** Manga and novels share their tables; the source tells them apart. */
fun readKind(sourceId: Long): RecentsKind =
    if (LnReaderNovelSource.isLnReaderId(sourceId)) RecentsKind.NOVEL else RecentsKind.MANGA

/**
 * The items of the [shown] kinds whose title matches [query], mixed by time, split into days with one row per title
 * inside a day.
 */
fun <T> recentsDays(
    items: List<RecentsItem<T>>,
    shown: Set<RecentsKind>,
    query: String? = null,
    dateOf: (epochMillis: Long) -> LocalDate = Long::toLocalDate,
): List<RecentsDay<T>> = items
    .filter { it.key.kind in shown && (query.isNullOrBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
    .sortedByDescending { it.time }
    .groupBy { dateOf(it.time) }
    .map { (date, dayItems) ->
        RecentsDay(date, dayItems.groupBy { it.key.kind to it.titleId }.values.map { RecentsRow(it) })
    }

/** Takes [keys] out when all of them are selected, adds them otherwise. */
fun Set<RecentsKey>.toggledRow(keys: List<RecentsKey>): Set<RecentsKey> =
    if (containsAll(keys)) this - keys.toSet() else this + keys

/** The selected items in the order listed. What left the list no longer counts, so nothing unseen is acted on. */
fun <T> List<RecentsDay<T>>.selected(keys: Set<RecentsKey>): List<RecentsItem<T>> =
    flatMap { day -> day.rows.flatMap { row -> row.items } }.filter { it.key in keys }

/** A selection split by where its actions go: anime to one side, manga and novels to the other. */
fun <T> List<RecentsItem<T>>.partitionAnime(): Pair<List<RecentsItem<T>>, List<RecentsItem<T>>> =
    partition { it.key.kind == RecentsKind.ANIME }
