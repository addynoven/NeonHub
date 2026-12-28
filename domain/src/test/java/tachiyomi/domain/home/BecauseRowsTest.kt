package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.model.RelatedKind

class BecauseRowsTest {

    private fun title(
        name: String,
        lastRead: Long = 0,
        favorite: Boolean = true,
        started: Boolean = true,
        hasRelated: Boolean = true,
        score: Double = 0.0,
        finishDate: Long = 0,
        ids: Set<String> = emptySet(),
    ) = HomeTitle(
        isAnime = true,
        id = name.hashCode().toLong(),
        source = 1,
        url = name,
        title = name,
        author = null,
        artist = null,
        genres = emptyList(),
        coverUrl = null,
        favorite = favorite,
        secret = false,
        lastRead = lastRead,
        completed = false,
        started = started,
        hasRelated = hasRelated,
        score = score,
        finishDate = finishDate,
        ids = ids,
    )

    @Test
    fun `history first and newest first, then imported titles by score and finish date`() {
        val seeds = BecauseRows.seeds(
            listOf(
                title("low", score = 5.0),
                title("old", lastRead = 1),
                title("high, early", score = 9.0, finishDate = 1),
                title("high, late", score = 9.0, finishDate = 2),
                title("new", lastRead = 2),
                title("never started", started = false),
                title("not in the library", favorite = false),
                title("nothing saved", lastRead = 3, hasRelated = false),
            ),
        )

        seeds.map { it.title } shouldBe listOf("new", "old", "high, late", "high, early", "low")
    }

    @Test
    fun `two titles of one series give one row`() {
        val series = BecauseRows.Series()

        series.take(listOf("season 1"), listOf("season 2", "manga")) shouldBe true
        series.take(listOf("season 2"), listOf("season 1")) shouldBe false
        series.take(listOf("spin-off"), listOf("season 1")) shouldBe false
        series.take(listOf("manga"), emptyList()) shouldBe false
        series.take(listOf("another show"), listOf("its sequel")) shouldBe true
    }

    @Test
    fun `a title is shown once, in the first row that has it`() {
        val shown = BecauseRows.Shown<String> { listOf(it) }

        shown.add(listOf("a", "b", "c"), visible = 2) shouldBe listOf("a", "b", "c")
        // "c" was beyond what the first row shows, so a later row may have it
        shown.add(listOf("b", "c", "d", "d")) shouldBe listOf("c", "d")
        shown.add(listOf("a", "d")) shouldBe emptyList()
    }

    @Test
    fun `the watched show is not offered under its tracker's other name`() {
        val watched = title("Watched Show", lastRead = 1, ids = setOf("jikan:7"))
        val index = HomeIndex(listOf(watched))

        index.isInLibrary(true, "Its Other Name", ids = setOf("jikan:7")) shouldBe true
        index.isInLibrary(false, "Its Other Name", ids = setOf("jikan:7")) shouldBe false
        BecauseMix.mix(
            watched.title,
            listOf(
                BecauseCandidate("x", "Its Other Name", RelatedKind.SIDE_STORY, setOf("jikan:7"), true),
            ),
            { false },
            { false },
            10,
            entryIsAnime = true,
            entryIds = watched.ids,
        ) shouldBe emptyList()
    }

    @Test
    fun `an adaptation with the watched show's name is still another work`() {
        BecauseMix.mix(
            "Show",
            listOf(BecauseCandidate("manga", "Show", RelatedKind.SOURCE, isAnime = false)),
            { false },
            { false },
            10,
            entryIsAnime = true,
        ) shouldBe listOf(BecauseItem("manga", BecauseLabel.ADAPTATION))
    }

    @Test
    fun `further because rows go between the other rows`() {
        val rows = listOf("continue", "because", "popular", "latest")

        HomeRowOrder.spread(rows, { it == "because" }, listOf("b2", "b3", "b4")) shouldBe
            listOf("continue", "because", "popular", "b2", "latest", "b3", "b4")
        HomeRowOrder.spread(listOf("popular"), { it == "because" }, listOf("b2")) shouldBe listOf("popular")
    }

    @Test
    fun `each title's row has its own key`() {
        HomeRowKeys.of(HomeRowType.BECAUSE) shouldBe "because"
        HomeRowKeys.of(HomeRowType.BECAUSE, 5, person = "/show") shouldBe "because:5:/show"
    }
}
