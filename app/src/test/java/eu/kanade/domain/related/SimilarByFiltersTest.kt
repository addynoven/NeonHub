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
    private class Box(name: String) : Filter.CheckBox(name)
    private class Boxes(name: String, boxes: List<Filter<*>>) : Filter.Group<Filter<*>>(name, boxes)
    private class Three(name: String) : AnimeFilter.TriState(name)
    private class AnimeGroup(name: String, list: List<AnimeFilter<*>>) : AnimeFilter.Group<AnimeFilter<*>>(name, list)

    @Test
    fun `boxes in groups inside a tag group are ticked, at most two and in the order given`() {
        val boxes = listOf(Box("apple"), Box("kites"), Box("lighthouse"))
        val other = Box("kites")
        val filters = FilterList(Boxes("Extras", listOf(other)), Boxes("Tags", listOf(Boxes("A-Z", boxes))))

        filters.fill(SimilarPlan.Request.Ticked(listOf("lighthouse", "kites", "apple")))

        boxes.map { it.state } shouldBe listOf(false, true, true)
        other.state shouldBe false
    }

    @Test
    fun `an anime extension's tri states inside groups are included`() {
        val tags = listOf(Three("kites"), Three("lighthouse"))
        val filters = AnimeFilterList(AnimeGroup("Tags", listOf(AnimeGroup("K-L", tags))))

        filters.fill(SimilarPlan.Request.Ticked(listOf("lighthouse")))

        tags.map { it.state } shouldBe listOf(AnimeFilter.TriState.STATE_IGNORE, AnimeFilter.TriState.STATE_INCLUDE)
    }

    @Test
    fun `while the boxes are not loaded nothing can be ticked`() {
        GenreFilterMapper.apply(FilterList(Boxes("Tags", emptyList())), listOf("kites")) shouldBe 0
    }

    @Test
    fun `a name is searched in quotes`() {
        SimilarPlan.Request.Quoted("Ann Field").query shouldBe "\"Ann Field\""
        SimilarPlan.Request.Filled("Tags", "kites").query shouldBe ""
    }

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

        list.fill(SimilarPlan.Request.Filled("Tags", "kites"))

        list.textFilters().map { it.state } shouldBe listOf("", "kites")
    }

    @Test
    fun `a failed request leaves the list to be asked again, the others are kept`() = runBlocking<Unit> {
        val plan = listOf(SimilarPlan.Request.Filled("Artist", "a"), SimilarPlan.Request.Filled("Tags", "b"))

        val (found, complete) = runSimilar(-102L, plan) {
            if ((it as SimilarPlan.Request.Filled).filter == "Artist") error("down") else listOf(it.value)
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

    @Test
    fun `saved lists remember whether the tags were asked`() {
        val entry = Manga.create().copy(source = -104L, url = "/1", ogTitle = "Blue Kite")
        fun saved(tags: Boolean) = SyncMangaRelatedTitles.Outcome(
            listOf("" to listOf(entry)),
            similarAsked = true,
            tagsAsked = tags,
        ).toRows(1L).toMangaOutcome()

        saved(true).tagsAsked shouldBe true
        saved(false).tagsAsked shouldBe false
        saved(false).similarAsked shouldBe true
    }
}
