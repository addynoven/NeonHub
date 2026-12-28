package eu.kanade.domain.ui.model

import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource

/** Whether an entry from [sourceId] belongs under this choice. Novels are the entries of LNReader plugin sources. */
fun ReadSubTab.matches(sourceId: Long): Boolean = when (this) {
    ReadSubTab.ALL -> true
    ReadSubTab.MANGA -> !LnReaderNovelSource.isLnReaderId(sourceId)
    ReadSubTab.NOVELS -> LnReaderNovelSource.isLnReaderId(sourceId)
}

fun <T> List<T>.filterRead(filter: ReadSubTab, sourceId: (T) -> Long): List<T> =
    if (filter == ReadSubTab.ALL) this else filter { filter.matches(sourceId(it)) }

/** What a screen shows for the [stored] choice. With one kind switched on, that kind; the choice is not offered then. */
fun ContentVisibility.readFilter(stored: ReadSubTab): ReadSubTab =
    stored.takeIf { it in readSubTabs } ?: readSubTabs.firstOrNull() ?: ReadSubTab.ALL
