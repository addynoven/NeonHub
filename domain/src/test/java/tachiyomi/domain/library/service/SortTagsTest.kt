package tachiyomi.domain.library.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SortTagsTest {

    @Test
    fun `the stored tags come back in their order`() {
        SortTags.parse(setOf("1|Drama", "0|Action", "2|Comedy", "broken", "x|Nope")) shouldBe
            listOf("Action", "Drama", "Comedy")
        SortTags.parse(SortTags.encode(listOf("b", "a"))) shouldBe listOf("b", "a")
    }

    @Test
    fun `a tag that is blank or already there is not added`() {
        SortTags.add(listOf("Action"), "  ") shouldBe null
        SortTags.add(listOf("Action"), "action") shouldBe null
        SortTags.add(listOf("Action"), " Drama ") shouldBe listOf("Action", "Drama")
    }

    @Test
    fun `a tag moves to its new place and out of range is clamped`() {
        val tags = listOf("a", "b", "c")
        SortTags.move(tags, "c", 0) shouldBe listOf("c", "a", "b")
        SortTags.move(tags, "a", 5) shouldBe listOf("b", "c", "a")
        SortTags.move(tags, "z", 0) shouldBe tags
        SortTags.remove(tags, "b") shouldBe listOf("a", "c")
    }

    @Test
    fun `an entry ranks by its first listed tag and entries without one come last`() {
        val tags = listOf("Drama", "Action")
        SortTags.rank(tags, listOf("Action", "Drama")) shouldBe 0
        SortTags.rank(tags, listOf("Action")) shouldBe 1
        SortTags.rank(tags, listOf(" action ")) shouldBe 1
        SortTags.rank(tags, listOf("Romance")) shouldBe Int.MAX_VALUE
        SortTags.rank(tags, null) shouldBe Int.MAX_VALUE
    }
}
