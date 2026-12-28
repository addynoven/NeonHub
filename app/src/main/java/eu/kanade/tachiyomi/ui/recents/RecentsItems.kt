package eu.kanade.tachiyomi.ui.recents

import eu.kanade.domain.history.HistoryEntry
import eu.kanade.domain.recents.RecentsItem
import eu.kanade.domain.recents.RecentsKey
import eu.kanade.domain.recents.readKind
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import tachiyomi.domain.entries.manga.model.MangaCover

/** What one item of either list was made from, which its row is drawn and acted on with. */
sealed interface RecentsValue {
    val cover: Any
    val name: String
    val unread: Boolean

    data class AnimeUpdate(val item: AnimeUpdatesItem) : RecentsValue {
        override val cover: Any get() = item.update.coverData
        override val name: String get() = item.update.episodeName
        override val unread: Boolean get() = !item.update.seen
    }

    data class MangaUpdate(val item: MangaUpdatesItem) : RecentsValue {
        override val cover: Any get() = item.update.coverData
        override val name: String get() = item.update.chapterName
        override val unread: Boolean get() = !item.update.read
    }

    data class History(val entry: HistoryEntry) : RecentsValue {
        override val cover: Any get() = entry.coverData
        override val name: String get() = entry.itemName
        override val unread: Boolean get() = false
    }
}

val RecentsValue.isDownloaded: Boolean
    get() = when (this) {
        is RecentsValue.AnimeUpdate -> item.downloadStateProvider() == AnimeDownload.State.DOWNLOADED
        is RecentsValue.MangaUpdate -> item.downloadStateProvider() == MangaDownload.State.DOWNLOADED
        is RecentsValue.History -> false
    }

fun animeUpdateItems(items: List<AnimeUpdatesItem>): List<RecentsItem<RecentsValue>> = items.map {
    RecentsItem(
        key = RecentsKey(RecentsKind.ANIME, it.update.episodeId),
        titleId = it.update.animeId,
        title = it.update.animeTitle,
        time = it.update.dateFetch,
        value = RecentsValue.AnimeUpdate(it),
    )
}

fun mangaUpdateItems(items: List<MangaUpdatesItem>): List<RecentsItem<RecentsValue>> = items.map {
    RecentsItem(
        key = RecentsKey(readKind(it.update.sourceId), it.update.chapterId),
        titleId = it.update.mangaId,
        title = it.update.mangaTitle,
        time = it.update.dateFetch,
        value = RecentsValue.MangaUpdate(it),
    )
}

fun animeHistoryItems(entries: List<HistoryEntry>): List<RecentsItem<RecentsValue>> =
    entries.map { historyItem(RecentsKind.ANIME, it) }

fun mangaHistoryItems(entries: List<HistoryEntry>): List<RecentsItem<RecentsValue>> =
    entries.map { historyItem(readKind((it.coverData as MangaCover).sourceId), it) }

private fun historyItem(kind: RecentsKind, entry: HistoryEntry): RecentsItem<RecentsValue> = RecentsItem(
    key = RecentsKey(kind, entry.historyId),
    titleId = entry.titleId,
    title = entry.title,
    time = entry.viewedAt,
    value = RecentsValue.History(entry),
)
