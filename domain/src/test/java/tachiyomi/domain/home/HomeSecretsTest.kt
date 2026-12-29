package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HomeSecretsTest {

    private fun title(id: Long, name: String, secret: Boolean = false, favorite: Boolean = false) = HomeTitle(
        isAnime = false,
        id = id,
        source = 1,
        url = "/$id",
        title = name,
        author = "Mo Mo",
        artist = null,
        genres = listOf("Action"),
        coverUrl = null,
        favorite = favorite,
        secret = secret,
        lastRead = id,
        completed = false,
    )

    private val index = HomeIndex(
        listOf(
            title(1, "Open"),
            title(2, "Hidden", secret = true, favorite = true),
            title(3, "Also open"),
            title(4, "Kept", favorite = true),
        ),
    )

    @Test
    fun `a secret title is no taste, row or suggestion of its own`() {
        index.visible.map { it.title } shouldBe listOf("Open", "Also open", "Kept")
        index.known(false, "Hidden") shouldBe null
        // Three read titles by one writer are needed, and the secret one does not count
        AuthorRule.candidates(
            index.visible.take(2).map { ReadCredits(it.source, it.author, it.artist, it.lastRead) },
        ) shouldBe emptyList()
    }

    @Test
    fun `a secret title is recognised by its url or its name wherever it comes from`() {
        index.isSecret(false, "Renamed", source = 1, url = "/2") shouldBe true
        index.isSecret(false, "HIDDEN", source = 9, url = "/elsewhere") shouldBe true
        index.isSecret(false, "Open", source = 1, url = "/1") shouldBe false
        // An anime of the same name is another title
        index.isSecret(true, "Hidden", source = null, url = null) shouldBe false
    }

    @Test
    fun `library titles are known by url and name`() {
        index.isInLibrary(false, "Kept") shouldBe true
        index.isInLibrary(false, "Other name", source = 1, url = "/4") shouldBe true
        index.isInLibrary(false, "Open", source = 1, url = "/1") shouldBe false
    }
}
