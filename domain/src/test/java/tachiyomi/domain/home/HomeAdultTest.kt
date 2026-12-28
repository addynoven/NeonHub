package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class HomeAdultTest {

    private fun hides(
        showAdult: Boolean = false,
        nsfwSource: Boolean = false,
        sourceName: String = "Paper Lantern",
        genres: List<String> = listOf("Comedy"),
    ) = HomeAdult.hides(showAdult, nsfwSource, sourceName, genres)

    @Test
    fun `an NSFW source is left out only while the switch is off`() {
        hides(nsfwSource = true) shouldBe true
        hides(showAdult = true, nsfwSource = true) shouldBe false
        hides() shouldBe false
    }

    @Test
    fun `E-Hentai is known by its name without an extension`() {
        hides(sourceName = "E-Hentai") shouldBe true
    }

    @Test
    fun `a genre is enough, ecchi is not`() {
        hides(genres = listOf("Smut")) shouldBe true
        hides(genres = listOf("Ecchi")) shouldBe false
    }

    @Test
    fun `Mature alone is not adult on Home`() {
        hides(genres = listOf("Mature")) shouldBe false
        hides(genres = listOf("Drama", " MATURE ")) shouldBe false
    }

    @Test
    fun `Mature beside a real adult tag or an NSFW source is still left out`() {
        hides(genres = listOf("Mature", "Smut")) shouldBe true
        hides(genres = listOf("Mature 18+")) shouldBe true
        hides(nsfwSource = true, genres = listOf("Mature")) shouldBe true
    }

    @Test
    fun `rows the user added stay as they are`() {
        listOf(HomeRowType.POPULAR, HomeRowType.LATEST, HomeRowType.SEARCH, HomeRowType.PINNED_AUTHOR)
            .none(HomeAdult::filtersRow) shouldBe true
        listOf(HomeRowType.CONTINUE, HomeRowType.BECAUSE, HomeRowType.AUTHOR)
            .all(HomeAdult::filtersRow) shouldBe true
    }

    @Test
    fun `the banner falls to the next title`() = runTest {
        val adult = HistoryItem(isAnime = false, entryId = 1, itemId = 10, readAt = 200, finished = false)
        val other = HistoryItem(isAnime = false, entryId = 2, itemId = 20, readAt = 100, finished = false)
        val genres = mapOf(1L to listOf("Hentai"), 2L to listOf("Comedy"))

        val left = listOf(adult, other).filterNot { hides(genres = genres.getValue(it.entryId)) }

        ContinueChoice.choose(left) { null }?.history shouldBe other
    }
}
