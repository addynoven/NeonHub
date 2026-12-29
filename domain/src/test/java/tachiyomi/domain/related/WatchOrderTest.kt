package tachiyomi.domain.related

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles

class WatchOrderTest {

    private fun media(id: String, title: String, kind: RelatedKind) =
        RelatedMedia("test", id, title, kind = kind)

    private val titles = RelatedTitles(
        chain = listOf(
            media("1", "Show", RelatedKind.PREQUEL),
            media("2", "Show 2", RelatedKind.CURRENT),
            media("3", "Show 3", RelatedKind.SEQUEL),
        ),
        sideStories = listOf(
            media("4", "Show: Special", RelatedKind.SIDE_STORY),
            media("5", "Show: Movie", RelatedKind.SPIN_OFF),
        ),
        recommendations = listOf(
            media("6", "Other", RelatedKind.RECOMMENDATION),
            media("7", "Yet Another", RelatedKind.RECOMMENDATION),
        ),
    )

    @Test
    fun `the source's own relations come first and unmatched ones are kept`() {
        val merged = WatchOrder.merge(listOf("Show 3" to "Sequel", "Unknown OVA" to "Other"), titles) { it }

        merged.chain.map {
            (it as? WatchOrder.Item.Local<*>)?.entry ?: (it as WatchOrder.Item.External).media.title
        } shouldBe
            listOf("Unknown OVA", "Show", "Show 2", "Show 3")
        // The matched sequel opens in the source, the rest of the order is the provider's.
        (merged.chain[3] is WatchOrder.Item.Local<*>) shouldBe true
        (merged.chain[1] as WatchOrder.Item.External).position shouldBe 1
    }

    @Test
    fun `without source relations the provider's order is used as is`() {
        val merged = WatchOrder.merge(emptyList<Pair<String, String?>>(), titles) { it }

        merged.chain.size shouldBe 3
        merged.sideStories.size shouldBe 2
        merged.sideStories.all { it.position == null } shouldBe true
    }

    @Test
    fun `the open entry is never swapped for a source entry`() {
        val merged = WatchOrder.merge(listOf("Show 2" to "Same"), titles) { it }

        merged.chain.count { it is WatchOrder.Item.External && it.media.kind == RelatedKind.CURRENT } shouldBe 1
    }

    @Test
    fun `side stories the source already lists are not counted twice`() {
        val merged = WatchOrder.merge(listOf("Show: Special" to "Special"), titles) { it }

        merged.sideStories.map { it.media.externalId } shouldBe listOf("5")
    }

    @Test
    fun `recommendations keep everything found, the source's first`() {
        val local = (1..20).map { "Local $it" }

        val list = WatchOrder.recommendations(local + "Other", titles) { it }

        list.size shouldBe 22
        (list.last() as WatchOrder.Item.External).media.title shouldBe "Yet Another"
    }

    @Test
    fun `the source's own suggestions are all kept, whatever their names`() {
        // Five galleries: three share one name, one has the open entry's name.
        val local = listOf(
            "/1" to "Blue Kite",
            "/2" to "Blue Kite",
            "/3" to "blue  kite ",
            "/4" to "Open",
            "/5" to "Fox",
        )

        val list = WatchOrder.recommendations(local, titles, listOf("Open")) { it.second }

        list.filterIsInstance<WatchOrder.Item.Local<Pair<String, String>>>().map { it.entry.first } shouldBe
            listOf("/1", "/2", "/3", "/4", "/5")
    }

    @Test
    fun `a provider's title is not recommended when its name is already shown`() {
        val found = RelatedTitles(
            recommendations = listOf(
                media("1", "Same Name", RelatedKind.RECOMMENDATION),
                media("2", "Twin", RelatedKind.RECOMMENDATION),
                media("3", "Twin", RelatedKind.RECOMMENDATION),
            ),
        )

        val list = WatchOrder.recommendations(listOf("Same Name"), found) { it }

        list.filterIsInstance<WatchOrder.Item.External>().map { it.media.externalId } shouldBe listOf("2")
    }

    @Test
    fun `a work of the related row is not recommended by a provider again, whatever it calls it`() {
        val found = titles.copy(
            recommendations = listOf(
                media("3", "Sanbanme", RelatedKind.RECOMMENDATION),
                media("90", "show: special", RelatedKind.RECOMMENDATION),
                media("91", "My Own Name", RelatedKind.RECOMMENDATION),
                media("92", "New One", RelatedKind.RECOMMENDATION),
            ),
        )

        val list = WatchOrder.recommendations(emptyList<String>(), found, listOf("My Own Name")) { it }

        list.map { (it as WatchOrder.Item.External).media.title } shouldBe listOf("New One")
    }

    @Test
    fun `a title with no order shows no watch order, even when the source has no relations either`() {
        val standalone = RelatedTitles(recommendations = titles.recommendations)

        WatchOrder.merge(emptyList<Pair<String, String?>>(), standalone) { it }.hasOrder shouldBe false
    }

    @Test
    fun `a chain that only holds you are here is not an order`() {
        val onlyCurrent = RelatedTitles(chain = listOf(media("2", "Show 2", RelatedKind.CURRENT)))

        WatchOrder.merge(emptyList<Pair<String, String?>>(), onlyCurrent) { it }.hasOrder shouldBe false
    }

    @Test
    fun `an order, side stories, or a relation of the source each make a watch order`() {
        WatchOrder.merge(emptyList<Pair<String, String?>>(), titles) { it }.hasOrder shouldBe true
        val sideOnly = RelatedTitles(sideStories = titles.sideStories)
        WatchOrder.merge(emptyList<Pair<String, String?>>(), sideOnly) { it }.hasOrder shouldBe true
        WatchOrder.merge(listOf("Show 3" to "Sequel"), RelatedTitles.EMPTY) { it }.hasOrder shouldBe true
    }

    private fun <L> WatchOrder.Row<L>.names() = items.map {
        (it as? WatchOrder.Item.Local<L>)?.entry?.toString() ?: (it as WatchOrder.Item.External).media.title
    }

    private fun row(titles: RelatedTitles, local: List<Pair<String, String?>> = emptyList()) =
        WatchOrder.row(WatchOrder.merge(local, titles) { it }) { it }

    @Test
    fun `the row holds the order, then the adaptations, then the side stories`() {
        val row = row(titles.copy(adaptations = listOf(media("8", "Show: The Book", RelatedKind.SOURCE))))

        row.names() shouldBe
            listOf("Show", "Show 2", "Show 3", "Show: The Book", "Show: Special", "Show: Movie")
        row.hasChain shouldBe true
    }

    @Test
    fun `nothing is in the row twice`() {
        val row = row(
            titles.copy(sideStories = titles.sideStories + titles.chain.first() + titles.sideStories.first()),
            local = listOf("Extra" to "Other", "Extra" to "Side story"),
        )

        row.names() shouldBe listOf("Extra", "Show", "Show 2", "Show 3", "Show: Special", "Show: Movie")
    }

    @Test
    fun `two providers naming the same work give one card, another format stays`() {
        val anime = media("9", "Show", RelatedKind.SIDE_STORY).copy(format = "TV", year = 2001)
        val row = row(
            RelatedTitles(
                adaptations = listOf(anime.copy(providerId = "other", externalId = "1")),
                sideStories = listOf(anime, anime.copy(externalId = "10", format = "MANGA")),
            ),
        )

        row.items.size shouldBe 2
    }

    @Test
    fun `without a real chain there is no order heading and no you are here`() {
        val row = row(
            RelatedTitles(
                chain = listOf(media("2", "Show 2", RelatedKind.CURRENT)),
                adaptations = listOf(media("8", "Show 2", RelatedKind.SOURCE)),
            ),
        )

        row.hasChain shouldBe false
        row.items.map { (it as WatchOrder.Item.External).media.externalId } shouldBe listOf("8")
    }

    @Test
    fun `a title with nothing related has an empty row`() {
        val standalone = RelatedTitles(
            chain = listOf(media("2", "Show 2", RelatedKind.CURRENT)),
            recommendations = titles.recommendations,
        )

        row(standalone).items shouldBe emptyList()
    }
}
