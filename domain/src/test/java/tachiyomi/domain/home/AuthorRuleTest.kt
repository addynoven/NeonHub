package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AuthorRuleTest {

    private class Result(val title: String, val credits: List<String>? = null)

    private fun credits(author: String?, artist: String? = null, source: Long = 1) =
        ReadCredits(source, author, artist, readAt = 1)

    @Test
    fun `three titles in one extension make a candidate, writers before artists`() {
        val read = listOf(
            credits("Mo Mo", "Drawer"),
            credits("Mo Mo", "Drawer"),
            // Word order and punctuation do not make another person
            credits("MO-mo", "Drawer"),
            credits("Mo Mo", "Drawer"),
            credits("Two Only"),
            credits("Two Only"),
            // The same person in another extension does not add up
            credits("Two Only", source = 2),
        )

        AuthorRule.candidates(read).map { it.name to it.titleCount } shouldBe listOf("Mo Mo" to 4, "Drawer" to 4)
    }

    @Test
    fun `placeholders are nobody`() {
        AuthorRule.candidates(List(3) { credits("Unknown", "N/A") }).shouldBeEmpty()
    }

    private suspend fun search(
        author: Boolean,
        artist: Boolean,
        answers: Map<AuthorSearchMode, List<Result>>,
        asked: MutableList<AuthorSearchMode> = mutableListOf(),
    ) = AuthorRule.search(
        person = "Mo Mo",
        modes = AuthorRule.searchModes(author, artist),
        run = {
            asked += it
            answers[it].orEmpty()
        },
        titleOf = Result::title,
        creditsOf = Result::credits,
    ).map { it.title }

    @Test
    fun `the writer is tried first`() = runTest {
        val asked = mutableListOf<AuthorSearchMode>()
        val answers = mapOf(AuthorSearchMode.AUTHOR_FILTER to listOf(Result("Written")))

        search(author = true, artist = true, answers, asked) shouldBe listOf("Written")
        asked shouldBe listOf(AuthorSearchMode.AUTHOR_FILTER)
    }

    @Test
    fun `then the artist`() = runTest {
        val asked = mutableListOf<AuthorSearchMode>()
        val answers = mapOf(AuthorSearchMode.ARTIST_FILTER to listOf(Result("Drawn")))

        search(author = true, artist = true, answers, asked) shouldBe listOf("Drawn")
        asked shouldBe listOf(AuthorSearchMode.AUTHOR_FILTER, AuthorSearchMode.ARTIST_FILTER)
    }

    @Test
    fun `neither finds anything, so there is no row`() = runTest {
        search(author = true, artist = true, emptyMap()).shouldBeEmpty()
    }

    @Test
    fun `a text search is not believed without proof`() = runTest {
        val unproven = mapOf(AuthorSearchMode.TEXT to listOf(Result("Something"), Result("Else")))

        search(author = false, artist = false, unproven).shouldBeEmpty()
    }

    @Test
    fun `one checked result by the person proves a text search`() = runTest {
        val answers = mapOf(
            AuthorSearchMode.TEXT to listOf(
                Result("Known", listOf("Mo Mo")),
                Result("Unchecked"),
                Result("The Mo Mo story"),
            ),
        )

        search(author = false, artist = false, answers) shouldBe listOf("Known", "Unchecked")
    }

    @Test
    fun `a mixed text search keeps only what is known to be theirs`() = runTest {
        val answers = mapOf(
            AuthorSearchMode.TEXT to listOf(
                Result("Theirs", listOf("Mo Mo")),
                Result("Not theirs", listOf("Another")),
                Result("Unchecked"),
            ),
        )

        search(author = false, artist = false, answers) shouldBe listOf("Theirs")
    }
}
