package tachiyomi.domain.related

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.SimilarPlan.Request

class SimilarPlanTest {

    private val filters = listOf("Exclude tags", "Illustrator", "Circle name", "Tag list")

    @Test
    fun `the artist, then the group, then the rarest tags together`() {
        val requests = SimilarPlan.requests(
            filters,
            artist = "Ann Field, Bo Reed",
            author = "Paper Club",
            tags = listOf("common", "kites", "lighthouse"),
            tagCounts = mapOf("common" to 40, "kites" to 3, "lighthouse" to 1),
        )

        requests shouldBe listOf(
            Request("Illustrator", "Ann Field"),
            Request("Circle name", "Paper Club"),
            Request("Tag list", "lighthouse, kites"),
        )
    }

    @Test
    fun `a group that repeats the artist is not asked again`() {
        SimilarPlan.requests(filters, artist = "Ann Field", author = "ann field", tags = emptyList()) shouldBe
            listOf(Request("Illustrator", "Ann Field"))
    }

    @Test
    fun `without an artist filter the group, or else the author, stands in`() {
        SimilarPlan.requests(listOf("Groups"), "Ann Field", null, emptyList()) shouldBe
            listOf(Request("Groups", "Ann Field"))
        SimilarPlan.requests(listOf("Author"), "Ann Field", null, emptyList()) shouldBe
            listOf(Request("Author", "Ann Field"))
    }

    @Test
    fun `nothing is asked without a fitting filter or anything to put in it`() {
        SimilarPlan.requests(listOf("Pages", "Uploaded"), "Ann Field", null, listOf("kites")) shouldBe emptyList()
        SimilarPlan.requests(filters, artist = "Unknown", author = null, tags = listOf(" ")) shouldBe emptyList()
    }
}
