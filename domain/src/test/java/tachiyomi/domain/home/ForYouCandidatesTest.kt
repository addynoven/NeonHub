package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.system.measureTimeMillis

class ForYouCandidatesTest {

    private fun of(titles: List<HomeTitle>, kind: ForYouKind) =
        ForYouCandidates.build(titles, NOW).filter { it.kind == kind }

    @Test
    fun `two read titles make a person's row, and writing and drawing makes one row`() {
        val titles = listOf(
            title(1, author = "Ada Vale", artist = "Ada Vale"),
            title(2, author = "Ada Vale", artist = "Bo Reed"),
            title(3, artist = "Bo Reed"),
            title(4, author = "Once Only"),
        )

        of(titles, ForYouKind.AUTHOR).map { it.names.single() to it.readCount } shouldBe listOf("Ada Vale" to 2)
        of(titles, ForYouKind.ARTIST).map { it.names.single() to it.readCount } shouldBe listOf("Bo Reed" to 2)
    }

    @Test
    fun `a person is counted per extension and per kind of media`() {
        val titles = listOf(
            title(1, author = "Ada Vale", source = 1),
            title(2, author = "Ada Vale", source = 2),
            title(3, author = "Ada Vale", source = 1, isAnime = true),
        )

        of(titles, ForYouKind.AUTHOR).shouldBeEmpty()
    }

    // 30 read titles of one extension: all "Common", 8 "Lighthouse" + "Tides", 4 "Knights"
    private val genred = List(30) {
        val genres = buildList {
            add("Common")
            if (it < 8) addAll(listOf("Lighthouse", "Tides"))
            if (it in 8 until 12) add("Knights")
        }
        title(it + 1L, genres = genres)
    }

    @Test
    fun `genres read a lot become rows and genres on everything do not`() {
        // An imported backup: everything stored was read, nothing was ever opened
        val names = of(genred, ForYouKind.GENRE).map { it.names }

        names shouldContain listOf("Lighthouse")
        names shouldContain listOf("Knights")
        names.flatten() shouldNotContain "Common"
    }

    @Test
    fun `two genres that go together become a row of their own`() {
        of(genred, ForYouKind.GENRE).map { it.names } shouldContain listOf("Lighthouse", "Tides")
    }

    @Test
    fun `because rows start with the most read and most recent`() {
        val titles = listOf(
            title(1, readCount = 2, lastRead = NOW - 200 * DAY),
            title(2, readCount = 90, lastRead = NOW - DAY),
            title(3, readCount = 2, lastRead = NOW - DAY),
            title(4, lastRead = 0),
        )

        of(titles, ForYouKind.BECAUSE).sortedByDescending { it.strength }.map { it.seed!!.id } shouldBe
            listOf(2L, 3L, 1L)
    }

    @Test
    fun `left halfway needs four titles untouched for two months`() {
        val old = List(4) { title(it + 1L, lastRead = NOW - 90 * DAY) }
        val others = listOf(
            title(10, lastRead = NOW - 10 * DAY),
            title(11, lastRead = NOW - 90 * DAY, completed = true),
        )

        of(old + others, ForYouKind.HALFWAY).single().readCount shouldBe 4
        of(old.take(3) + others, ForYouKind.HALFWAY).shouldBeEmpty()
    }

    @Test
    fun `a big history is chosen from quickly`() {
        val titles = List(5_000) {
            title(
                id = it + 1L,
                source = it % 12L,
                author = "Writer ${it % 200}",
                genres = listOf("Genre ${it % 17}", "Genre ${it % 5}", "Common"),
                lastRead = if (it < 1_500) NOW - (it % 400) * DAY else 0,
            )
        }
        lateinit var candidates: List<ForYouCandidate>
        val millis = measureTimeMillis {
            candidates = ForYouCandidates.build(titles, NOW)
            val ordered = ForYouMix.order(candidates, seed = 1)
            ForYouFacts(titles, NOW)
            ordered.size shouldBe candidates.size
        }
        println("For you: ${candidates.size} candidates from 5000 titles in $millis ms")

        candidates.size shouldBeGreaterThan 200
        (millis < 5_000) shouldBe true
    }
}
