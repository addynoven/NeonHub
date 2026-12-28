package tachiyomi.domain.track

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TrackerTitleSearchTest {

    private val queries = mutableListOf<String>()

    private suspend fun search(names: TrackerTitleSearch.Names, catalogue: Map<String, List<String>>) =
        TrackerTitleSearch.search<String>(names, { it }, { it }) { query ->
            queries += query
            catalogue[query].orEmpty()
        }

    @Test
    fun `a good cleaned result stops the search`() = runTest {
        val names = TrackerTitleSearch.names("Berserk (Official Colored)")
        search(names, mapOf("Berserk" to listOf("Berserk"))) shouldContainExactly listOf("Berserk")
        queries shouldContainExactly listOf("Berserk")
    }

    @Test
    fun `a title that needs its brackets is found as written`() = runTest {
        val names = TrackerTitleSearch.names("Sword Art Online (Alternative) Gun Gale Online")
        val full = "Sword Art Online (Alternative) Gun Gale Online"
        search(names, mapOf(full to listOf(full))) shouldContainExactly listOf(full)
        queries shouldContainExactly listOf("Sword Art Online Gun Gale Online", full)
    }

    @Test
    fun `both halves are searched, merged and ranked by the best half`() = runTest {
        val names = TrackerTitleSearch.names("Sousou no Frieren | Frieren: Beyond Journey's End")
        val results = search(
            names,
            mapOf(
                "Sousou no Frieren" to listOf("Sousou no Frieren", "Sousou no Frieren: Mini Anime"),
                "Frieren: Beyond Journey's End" to listOf(
                    "Frieren: Beyond Journey's End Spin-off",
                    "Sousou no Frieren",
                ),
            ),
        )
        results.first() shouldBe "Sousou no Frieren"
        results.size shouldBe 3
        queries.size shouldBe 2
    }

    @Test
    fun `alternative titles are tried last`() = runTest {
        val names = TrackerTitleSearch.names("Midsummer Days [English]", listOf("[サークル] 真夏の日々"))
        search(names, mapOf("真夏の日々" to listOf("真夏の日々"))) shouldContainExactly listOf("真夏の日々")
        queries shouldContainExactly listOf("Midsummer Days", "Midsummer Days [English]", "真夏の日々")
    }

    @Test
    fun `one failing query does not lose the others, all failing is an error`() = runTest {
        val names = TrackerTitleSearch.names("Dandadan (Dub)")
        TrackerTitleSearch.search<String>(names, { it }, { it }) {
            if (it == "Dandadan") error("offline") else listOf("Dandadan")
        } shouldContainExactly listOf("Dandadan")
        assertThrows<IllegalStateException> {
            TrackerTitleSearch.search<String>(names, { it }, { it }) { error("offline") }
        }
    }

    @Test
    fun `only a single exact title is certain`() {
        val names = TrackerTitleSearch.names("Hunter x Hunter (Dub)")
        fun certain(vararg titles: String) = TrackerTitleSearch.certainMatch(names, titles.toList()) { it }
        certain("Hunter x Hunter", "Hunter x Hunter: Phantom Rouge") shouldBe "Hunter x Hunter"
        certain("Hunter x Hunter", "Hunter x Hunter (2011)") shouldBe null
        certain("Hunter x Hunter 2") shouldBe null
        certain("Hunter Hunter Hunter") shouldBe null
    }

    @Test
    fun `a season never matches another season`() {
        val names = TrackerTitleSearch.names("Vinland Saga Season 2")
        TrackerTitleSearch.certainMatch(names, listOf("Vinland Saga")) { it } shouldBe null
        TrackerTitleSearch.suggestion(names, listOf("Vinland Saga")) { it } shouldBe null
    }

    @Test
    fun `a close title is suggested, an unrelated one is not`() {
        val names = TrackerTitleSearch.names("The Apothecary Diaries")
        TrackerTitleSearch.suggestion(names, listOf("Apothecary Diaries")) { it } shouldBe "Apothecary Diaries"
        TrackerTitleSearch.suggestion(names, listOf("Blue Lock")) { it } shouldBe null
    }
}
