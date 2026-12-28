package eu.kanade.domain.recents

import eu.kanade.domain.ui.model.RecentsChip
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.domain.ui.model.recentsShown
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.updates.model.UpdatesStateFilters

private const val DAY = 86_400_000L

class RecentsListTest {

    private val dateOf = { millis: Long -> LocalDate.fromEpochDays((millis / DAY).toInt()) }

    private fun item(kind: RecentsKind, id: Long, titleId: Long, time: Long, seen: Boolean = false) =
        RecentsItem(RecentsKey(kind, id), titleId, "title $titleId", time, seen)

    private val items = listOf(
        item(RecentsKind.MANGA, id = 1, titleId = 7, time = DAY + 10),
        item(RecentsKind.ANIME, id = 1, titleId = 7, time = DAY + 30),
        item(RecentsKind.NOVEL, id = 2, titleId = 8, time = DAY + 20, seen = true),
        item(RecentsKind.ANIME, id = 3, titleId = 9, time = 5),
    )

    private fun <T> List<RecentsDay<T>>.keys() = map { day -> day.rows.map { row -> row.keys } }

    @Test
    fun `the kinds are mixed by time and split into days`() {
        val days = recentsDays(items, RecentsKind.entries.toSet(), dateOf = dateOf)

        assertEquals(listOf(LocalDate.fromEpochDays(1), LocalDate.fromEpochDays(0)), days.map { it.date })
        assertEquals(
            listOf(RecentsKind.ANIME, RecentsKind.NOVEL, RecentsKind.MANGA),
            days.first().rows.map { it.kind },
        )
    }

    @Test
    fun `one title on one day is one row, newest first, and kinds never share a row`() {
        val more = items + item(RecentsKind.MANGA, id = 4, titleId = 7, time = DAY + 40) +
            item(RecentsKind.MANGA, id = 5, titleId = 7, time = 1)

        val days = recentsDays(more, RecentsKind.entries.toSet(), dateOf = dateOf)

        assertEquals(listOf(4L, 1L), days.first().rows.first().items.map { it.key.id })
        assertEquals(3, days.first().rows.size)
        assertEquals(listOf(5L), days.last().rows.last().items.map { it.key.id })
    }

    @Test
    fun `a chip and the filters narrow the list together`() {
        val unread = UpdatesStateFilters(unread = TriState.ENABLED_IS)
        val filtered = items.filter { unread.matches(seen = it.value, hasProgress = false, isDownloaded = false) }

        val novels = recentsDays(filtered, recentsShown(RecentsKind.entries, RecentsChip.NOVELS), dateOf = dateOf)
        val anime = recentsDays(filtered, recentsShown(RecentsKind.entries, RecentsChip.ANIME), dateOf = dateOf)

        assertEquals(emptyList<Any>(), novels)
        assertEquals(
            listOf(listOf(listOf(RecentsKey(RecentsKind.ANIME, 1))), listOf(listOf(RecentsKey(RecentsKind.ANIME, 3)))),
            anime.keys(),
        )
    }

    @Test
    fun `search matches the title whatever its case`() {
        val days = recentsDays(items, RecentsKind.entries.toSet(), query = " TITLE 8 ", dateOf = dateOf)

        assertEquals(listOf(listOf(listOf(RecentsKey(RecentsKind.NOVEL, 2)))), days.keys())
    }

    @Test
    fun `a mixed selection is split by the side that acts on it`() {
        val days = recentsDays(items, RecentsKind.entries.toSet(), dateOf = dateOf)
        val selection = emptySet<RecentsKey>()
            .toggledRow(listOf(RecentsKey(RecentsKind.ANIME, 1)))
            .toggledRow(listOf(RecentsKey(RecentsKind.MANGA, 1)))
            .toggledRow(listOf(RecentsKey(RecentsKind.NOVEL, 2)))

        val (anime, read) = days.selected(selection).partitionAnime()

        assertEquals(listOf(RecentsKey(RecentsKind.ANIME, 1)), anime.map { it.key })
        assertEquals(listOf(RecentsKind.NOVEL, RecentsKind.MANGA), read.map { it.key.kind })
    }

    @Test
    fun `a selected item that left the list is not acted on`() {
        val days = recentsDays(items, setOf(RecentsKind.MANGA), dateOf = dateOf)

        val selected = days.selected(setOf(RecentsKey(RecentsKind.ANIME, 1), RecentsKey(RecentsKind.MANGA, 1)))

        assertEquals(listOf(RecentsKey(RecentsKind.MANGA, 1)), selected.map { it.key })
    }

    @Test
    fun `tapping a selected row takes all of it out`() {
        val row = listOf(RecentsKey(RecentsKind.MANGA, 1), RecentsKey(RecentsKind.MANGA, 4))

        assertEquals(row.toSet(), setOf(row.first()).toggledRow(row))
        assertEquals(emptySet<RecentsKey>(), row.toSet().toggledRow(row))
    }

    @Test
    fun `plugin sources are novels`() {
        assertEquals(RecentsKind.NOVEL, readKind(LnReaderNovelSource.sourceIdFor("plugin")))
        assertEquals(RecentsKind.MANGA, readKind(1234L))
    }
}
