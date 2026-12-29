package tachiyomi.domain.track

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SearchTitleTest {

    @Test
    fun `tags and release noise are removed`() {
        SearchTitle.clean("Berserk (Official Colored)") shouldBe "Berserk"
        SearchTitle.clean("Frieren: Beyond Journey's End (Dub)") shouldBe "Frieren: Beyond Journey's End"
        SearchTitle.clean("Chainsaw Man [Uncensored] {HQ}") shouldBe "Chainsaw Man"
        SearchTitle.clean("【推しの子】Oshi no Ko（Sub）") shouldBe "Oshi no Ko"
        SearchTitle.clean("One Piece - Digital Colored") shouldBe "One Piece"
        SearchTitle.clean("Jujutsu Kaisen English Dub") shouldBe "Jujutsu Kaisen"
        SearchTitle.clean("Attack on Titan Uncut") shouldBe "Attack on Titan"
        SearchTitle.clean("[Circle (Artist)] Midsummer Days (Parody) [English] [Digital]") shouldBe "Midsummer Days"
    }

    @Test
    fun `season and part numbers stay`() {
        SearchTitle.clean("Vinland Saga Season 2 (Dub)") shouldBe "Vinland Saga Season 2"
        SearchTitle.clean("Mob Psycho 100 (Season 3)") shouldBe "Mob Psycho 100 Season 3"
        SearchTitle.clean("Overlord (III) [Sub]") shouldBe "Overlord III"
        SearchTitle.clean("JoJo's Bizarre Adventure Part 5 (Official Colored)") shouldBe
            "JoJo's Bizarre Adventure Part 5"
    }

    @Test
    fun `a title is never emptied`() {
        SearchTitle.clean("[Oshi no Ko]") shouldBe "Oshi no Ko"
        SearchTitle.clean("Raw") shouldBe "Raw"
        SearchTitle.clean("(Sub)") shouldBe "Sub"
        SearchTitle.clean("Colored Uncut") shouldBe "Colored"
    }

    @Test
    fun `names joined with a bar are split with or without spaces`() {
        val expected = listOf("Sousou no Frieren", "Frieren: Beyond Journey's End")
        SearchTitle.parts("Sousou no Frieren | Frieren: Beyond Journey's End") shouldContainExactly expected
        SearchTitle.parts("Sousou no Frieren|Frieren: Beyond Journey's End") shouldContainExactly expected
        SearchTitle.parts("Sousou no Frieren｜Frieren: Beyond Journey's End [English]") shouldContainExactly expected
        SearchTitle.parts("Fate/stay night") shouldContainExactly listOf("Fate/stay night")
    }

    @Test
    fun `alternative titles are read from the description`() {
        val nhentai = "Full English and Japanese titles:\n[Circle] Midsummer Days [English]\n[サークル] 真夏の日々\n\nPages: 24"
        SearchTitle.alternativeTitles(nhentai) shouldContainExactly
            listOf("[Circle] Midsummer Days [English]", "[サークル] 真夏の日々")
        SearchTitle.alternativeTitles("A story.\nAlternative Names: Kimetsu no Yaiba; 鬼滅の刃") shouldContainExactly
            listOf("Kimetsu no Yaiba", "鬼滅の刃")
        SearchTitle.alternativeTitles("A story about other names.") shouldBe emptyList()
    }

    @Test
    fun `a markdown list of alternative names is read, the links after it are not`() {
        val description = "A gardener.\n\n**Alternative Names:**\n\n- The Invented Gardener\n- 架空の庭師\n" +
            "- Le Jardinier Inventé\n- Der Erfundene Gärtner\n\n**Links:**\n- [Somewhere](https://example.com)"

        SearchTitle.alternativeTitles(description) shouldContainExactly
            listOf("The Invented Gardener", "架空の庭師", "Le Jardinier Inventé", "Der Erfundene Gärtner")
    }

    @Test
    fun `a list of names ends where the list stops`() {
        SearchTitle.alternativeTitles("## Alternative Titles:\n- One Name\nRead it on our site") shouldContainExactly
            listOf("One Name")
        SearchTitle.alternativeTitles("Alternative Names:\n- One Name\n[Raw](https://example.com)") shouldContainExactly
            listOf("One Name")
        SearchTitle.alternativeTitles("Alternative Names:\n\nA story about a gardener.") shouldBe emptyList()
    }
}
