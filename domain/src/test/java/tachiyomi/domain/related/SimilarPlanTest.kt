package tachiyomi.domain.related

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.SimilarPlan.Request
import tachiyomi.domain.related.SimilarPlan.Request.Filled
import tachiyomi.domain.related.SimilarPlan.Request.Quoted
import tachiyomi.domain.related.SimilarPlan.Request.Ticked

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
            Filled("Illustrator", "Ann Field"),
            Filled("Circle name", "Paper Club"),
            Filled("Tag list", "lighthouse, kites"),
        )
    }

    @Test
    fun `a group that repeats the artist is not asked again`() {
        SimilarPlan.requests(filters, artist = "Ann Field", author = "ann field", tags = emptyList()) shouldBe
            listOf(Filled("Illustrator", "Ann Field"))
    }

    @Test
    fun `without an artist filter the group, or else the author, stands in`() {
        SimilarPlan.requests(listOf("Groups"), "Ann Field", null, emptyList()) shouldBe
            listOf(Filled("Groups", "Ann Field"))
        SimilarPlan.requests(listOf("Author"), "Ann Field", null, emptyList()) shouldBe
            listOf(Filled("Author", "Ann Field"))
    }

    @Test
    fun `without a filter for a name, one plain search for the quoted artist, else the author`() {
        SimilarPlan.requests(emptyList(), "Ann Field", "Paper Club", emptyList()) shouldBe listOf(Quoted("Ann Field"))
        SimilarPlan.requests(emptyList(), null, "Paper Club", emptyList()) shouldBe listOf(Quoted("Paper Club"))
    }

    @Test
    fun `without a tag filter the tags are ticked, the rarest first`() {
        val requests: List<Request> = SimilarPlan.requests(
            emptyList(),
            artist = null,
            author = null,
            tags = listOf("common", "kites", "lighthouse"),
            tagCounts = mapOf("common" to 40, "kites" to 3, "lighthouse" to 1),
            canTick = { true },
        )

        requests shouldBe listOf(Ticked(listOf("lighthouse", "kites", "common")))
        requests.single().asksTags shouldBe true
    }

    @Test
    fun `nothing is asked with nothing to put in, and no tags while there is no box for them`() {
        SimilarPlan.requests(filters, artist = "Unknown", author = null, tags = listOf(" ")) shouldBe emptyList()
        SimilarPlan.requests(listOf("Pages"), "Ann Field", null, listOf("kites")) shouldBe listOf(Quoted("Ann Field"))
    }
}
