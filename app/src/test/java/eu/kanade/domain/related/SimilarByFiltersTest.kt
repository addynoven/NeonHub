package eu.kanade.domain.related

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.related.SimilarPlan

/** An invented extension whose filters are named its own way. */
class SimilarByFiltersTest {

    private class Text(name: String) : Filter.Text(name)
    private class Group(filters: List<Filter.Text>) : Filter.Group<Filter.Text>("Details", filters)
    private class AnimeText(name: String) : AnimeFilter.Text(name)

    private fun filters() = FilterList(Text("Illustrators"), Group(listOf(Text("Circle"), Text("Tag(s)"))))

    private fun FilterList.filled() = textFilters().filter { it.state.isNotEmpty() }.map { it.name to it.state }

    @Test
    fun `its filters are found, also inside a group, and one is filled at a time`() = runBlocking<Unit> {
        val plan = SimilarPlan.requests(
            filters().textFilters().map { it.name },
            artist = "Ann Field",
            author = "Paper Club",
            tags = listOf("kites", "lighthouse"),
        )

        val (found, complete) = runSimilar(-101L, plan) { listOf(filters().fill(it).filled()) }

        complete shouldBe true
        found.flatten() shouldBe listOf(
            listOf("Illustrators" to "Ann Field"),
            listOf("Circle" to "Paper Club"),
            listOf("Tag(s)" to "kites, lighthouse"),
        )
    }

    @Test
    fun `an anime extension's filters are filled the same way`() {
        val list = AnimeFilterList(AnimeText("Studio artist"), AnimeText("Tags"))

        list.fill(SimilarPlan.Request("Tags", "kites"))

        list.textFilters().map { it.state } shouldBe listOf("", "kites")
    }

    @Test
    fun `a failed request leaves the list to be asked again, the others are kept`() = runBlocking<Unit> {
        val plan = listOf(SimilarPlan.Request("Artist", "a"), SimilarPlan.Request("Tags", "b"))

        val (found, complete) = runSimilar(-102L, plan) {
            if (it.filter == "Artist") error("down") else listOf(it.value)
        }

        found shouldBe listOf(listOf("b"))
        complete shouldBe false
    }

    @Test
    fun `saved lists remember that the filter searches were made`() {
        val entry = Manga.create().copy(source = -103L, url = "/1", ogTitle = "Blue Kite")
        fun saved(asked: Boolean) =
            SyncMangaRelatedTitles.Outcome(listOf("" to listOf(entry)), similarAsked = asked).toRows(1L)
                .toMangaOutcome()

        saved(true).similarAsked shouldBe true
        saved(true).sourceSuggestions.single().second.map { it.url } shouldBe listOf("/1")
        saved(false).similarAsked shouldBe false
    }
}
