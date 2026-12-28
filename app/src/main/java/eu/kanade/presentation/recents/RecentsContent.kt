package eu.kanade.presentation.recents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.history.HistoryDayLabel
import eu.kanade.domain.history.HistoryMedia
import eu.kanade.domain.history.historyDayLabel
import eu.kanade.domain.recents.RecentsDay
import eu.kanade.domain.recents.RecentsKey
import eu.kanade.domain.recents.RecentsRow
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.presentation.components.calendar.rememberToday
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadIndicator
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.entries.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.history.itemLabel
import eu.kanade.presentation.history.progressLabel
import eu.kanade.presentation.history.title
import eu.kanade.presentation.updates.components.UpdateGridCard
import eu.kanade.presentation.updates.components.fetchTimeText
import eu.kanade.presentation.updates.components.rememberNow
import eu.kanade.presentation.updates.components.rememberUpdatesColumns
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.recents.RecentsValue
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import kotlinx.datetime.LocalDate
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

/** What the list and the cards can ask for. */
class RecentsRowActions(
    val selected: Set<RecentsKey>,
    val expanded: Set<String>,
    val selectionMode: Boolean,
    val onToggleSelected: (List<RecentsKey>) -> Unit,
    val onToggleExpanded: (String) -> Unit,
    val onOpen: (RecentsValue) -> Unit,
    val onOpenEntry: (RecentsKind, titleId: Long) -> Unit,
    val onDownloadAnime: (List<AnimeUpdatesItem>, EpisodeDownloadAction) -> Unit,
    val onDownloadManga: (List<MangaUpdatesItem>, ChapterDownloadAction) -> Unit,
)

@Composable
fun RecentsList(
    days: List<RecentsDay<RecentsValue>>,
    actions: RecentsRowActions,
    state: LazyListState,
    bottomPadding: PaddingValues,
) {
    val today = rememberToday()
    val now = rememberNow()
    FastScrollLazyColumn(state = state, contentPadding = bottomPadding) {
        days.forEach { day ->
            item(key = "day-${day.date}", contentType = "day") { DayHeader(day.date, today) }
            day.rows.forEach { row ->
                val rowKey = rowKey(day.date, row)
                val open = rowKey in actions.expanded
                item(key = rowKey, contentType = "row") {
                    Row(row, rowKey, day.date == today, now, open, actions, Modifier.animateItem())
                }
                if (open && row.items.size > 1 && row.latest.value !is RecentsValue.History) {
                    row.items.forEach { item ->
                        item(key = "$rowKey-${item.key.id}", contentType = "child") {
                            RecentsChildRow(
                                name = item.value.name,
                                unread = item.value.unread,
                                selected = item.key in actions.selected,
                                onClick = {
                                    if (actions.selectionMode) {
                                        actions.onToggleSelected(listOf(item.key))
                                    } else {
                                        actions.onOpen(item.value)
                                    }
                                },
                                onLongClick = { actions.onToggleSelected(listOf(item.key)) },
                                action = { DownloadAction(listOf(item.value), actions) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The same days as a grid of cover cards, for those who choose that under Display. */
@Composable
fun RecentsCards(
    days: List<RecentsDay<RecentsValue>>,
    actions: RecentsRowActions,
    state: LazyGridState,
    bottomPadding: PaddingValues,
) {
    val today = rememberToday()
    val now = rememberNow()
    LazyVerticalGrid(
        columns = GridCells.Fixed(rememberUpdatesColumns()),
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = MaterialTheme.padding.medium),
        contentPadding = bottomPadding,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        days.forEach { day ->
            item(key = "day-${day.date}", span = { GridItemSpan(maxLineSpan) }, contentType = "day") {
                DayHeader(day.date, today, horizontalPadding = false)
            }
            items(day.rows, key = { rowKey(day.date, it) }, contentType = { "card" }) { row ->
                Card(row, now, actions)
            }
        }
    }
}

private fun rowKey(date: LocalDate, row: RecentsRow<RecentsValue>): String =
    "row-$date-${row.kind}-${row.latest.titleId}"

@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, horizontalPadding: Boolean = true) {
    val label = when (val dayLabel = date.historyDayLabel(today)) {
        HistoryDayLabel.Today, HistoryDayLabel.Yesterday -> dayLabel
        else -> HistoryDayLabel.Date(showYear = date.year != today.year)
    }
    Text(
        text = label.title(date),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (horizontalPadding) MaterialTheme.padding.medium else 0.dp)
            .padding(top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Row(
    row: RecentsRow<RecentsValue>,
    rowKey: String,
    isToday: Boolean,
    now: Instant,
    open: Boolean,
    actions: RecentsRowActions,
    modifier: Modifier,
) {
    val value = row.latest.value
    val history = value as? RecentsValue.History
    val isGroup = history == null && row.items.size > 1
    RecentsListRow(
        kind = row.kind,
        cover = value.cover,
        title = row.latest.title,
        detail = if (history != null) historyDetail(row.kind, history) else updateDetail(row, isToday, now),
        selected = row.keys.all { it in actions.selected },
        selectionMode = actions.selectionMode,
        onClick = {
            when {
                actions.selectionMode -> actions.onToggleSelected(row.keys)
                isGroup -> actions.onToggleExpanded(rowKey)
                else -> actions.onOpen(value)
            }
        },
        onLongClick = { actions.onToggleSelected(row.keys) },
        onClickCover = { actions.onOpenEntry(row.kind, row.latest.titleId) },
        action = {
            if (history != null) {
                RecentsResumeButton(row.kind, enabled = !actions.selectionMode) { actions.onOpen(value) }
            } else {
                DownloadAction(row.items.map { it.value }, actions)
            }
        },
        modifier = modifier,
        unread = row.items.any { it.value.unread },
        progress = history?.takeIf { row.kind == RecentsKind.ANIME }?.entry?.progress
            ?.takeIf { it.position > 0 }?.fraction,
        expanded = open.takeIf { isGroup },
    )
}

/** "Episode 7 · 2 new · 2 h ago"; the time only for today, older days say it in their header. */
@Composable
private fun updateDetail(row: RecentsRow<RecentsValue>, isToday: Boolean, now: Instant): String {
    val count = row.items.size
    return listOfNotNull(
        row.latest.value.name,
        if (count > 1) pluralStringResource(TLMR.plurals.updates_subtitle_new, count, count) else null,
        if (isToday) fetchTimeText(row.latest.time, now) else null,
    ).joinToString(" · ")
}

/** "Episode 6 · 9 min left", "Chapter 3794 · page 12", "Chapter 13" or "Chapter 13 · finished". */
@Composable
private fun historyDetail(kind: RecentsKind, history: RecentsValue.History): String {
    val entry = history.entry
    val media = if (kind == RecentsKind.ANIME) HistoryMedia.Anime else HistoryMedia.Manga
    val progress = entry.progress
    val where = when {
        entry.isSeen -> stringResource(TLMR.strings.recents_finished)

        progress == null || progress.position <= 0 -> null

        // A novel only stores the paragraph, which tells a reader nothing
        kind == RecentsKind.NOVEL -> null

        kind == RecentsKind.MANGA -> stringResource(TLMR.strings.recents_page, (progress.position + 1).toString())

        else -> media.progressLabel(progress)
    }
    return listOfNotNull(media.itemLabel(entry), where).joinToString(" · ")
}

/** One download button for all of [values], showing the state furthest from done. */
@Composable
private fun DownloadAction(values: List<RecentsValue>, actions: RecentsRowActions) {
    val anime = values.filterIsInstance<RecentsValue.AnimeUpdate>().map { it.item }
    if (anime.isNotEmpty()) {
        val states = anime.map { it.downloadStateProvider() }
        val active = anime.firstOrNull { it.downloadStateProvider() == AnimeDownload.State.DOWNLOADING }
        EpisodeDownloadIndicator(
            enabled = !actions.selectionMode,
            downloadStateProvider = {
                when {
                    active != null -> AnimeDownload.State.DOWNLOADING
                    AnimeDownload.State.QUEUE in states -> AnimeDownload.State.QUEUE
                    AnimeDownload.State.ERROR in states -> AnimeDownload.State.ERROR
                    states.all { it == AnimeDownload.State.DOWNLOADED } -> AnimeDownload.State.DOWNLOADED
                    else -> AnimeDownload.State.NOT_DOWNLOADED
                }
            },
            downloadProgressProvider = (active ?: anime.first()).downloadProgressProvider,
            onClick = { actions.onDownloadAnime(anime, it) },
            fileSize = null,
        )
        return
    }
    val manga = values.filterIsInstance<RecentsValue.MangaUpdate>().map { it.item }
    if (manga.isEmpty()) return
    val states = manga.map { it.downloadStateProvider() }
    val active = manga.firstOrNull { it.downloadStateProvider() == MangaDownload.State.DOWNLOADING }
    ChapterDownloadIndicator(
        enabled = !actions.selectionMode,
        downloadStateProvider = {
            when {
                active != null -> MangaDownload.State.DOWNLOADING
                MangaDownload.State.QUEUE in states -> MangaDownload.State.QUEUE
                MangaDownload.State.ERROR in states -> MangaDownload.State.ERROR
                states.all { it == MangaDownload.State.DOWNLOADED } -> MangaDownload.State.DOWNLOADED
                else -> MangaDownload.State.NOT_DOWNLOADED
            }
        },
        downloadProgressProvider = (active ?: manga.first()).downloadProgressProvider,
        onClick = { actions.onDownloadManga(manga, it) },
    )
}

@Composable
private fun Card(row: RecentsRow<RecentsValue>, now: Instant, actions: RecentsRowActions) {
    val value = row.latest.value
    val history = (value as? RecentsValue.History)?.entry
    val selected = row.keys.all { it in actions.selected }
    val count = row.items.size
    val openEntry = { actions.onOpenEntry(row.kind, row.latest.titleId) }
    Box {
        UpdateGridCard(
            cover = value.cover,
            title = row.latest.title,
            subtitle = if (history != null) historyDetail(row.kind, value) else value.name,
            fetchTime = fetchTimeText(row.latest.time, now),
            seen = history?.isSeen ?: row.items.none { it.value.unread },
            seenText = stringResource(TLMR.strings.recents_finished),
            selected = selected,
            progress = history?.progress?.takeIf { it.position > 0 }?.fraction,
            bookmarked = false,
            fillermarked = false,
            onClick = {
                when {
                    actions.selectionMode -> actions.onToggleSelected(row.keys)
                    history == null && count > 1 -> openEntry()
                    else -> actions.onOpen(value)
                }
            },
            onLongClick = { actions.onToggleSelected(row.keys) },
            onClickTitle = openEntry.takeIf { !actions.selectionMode },
            extraCount = if (history == null) count - 1 else 0,
            extraCountText = "+${count - 1}",
            downloadIndicator = if (history == null && count == 1) {
                { DownloadAction(listOf(value), actions) }
            } else {
                null
            },
        )
        RecentsKindMark(row.kind, Modifier.align(Alignment.CenterEnd).padding(6.dp))
    }
}
