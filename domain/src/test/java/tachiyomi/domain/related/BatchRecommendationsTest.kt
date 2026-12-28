package tachiyomi.domain.related

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.service.BatchRecommendations

class BatchRecommendationsTest {

    private fun media(title: String, score: Int? = null, provider: String = "anilist", cover: String? = null) =
        RelatedMedia(
            providerId = provider,
            externalId = title,
            title = title,
            coverUrl = cover,
            score = score,
            kind = RelatedKind.RECOMMENDATION,
        )

    @Test
    fun `a title recommended for more entries comes first`() {
        val ranked = BatchRecommendations.rank(
            listOf(
                listOf(media("A", 90), media("B", 50)),
                listOf(media("B", 50), media("C", 99)),
                listOf(media("B", 50)),
            ),
            hiddenTitles = emptyList(),
        )
        ranked.map { it.media.title to it.count } shouldBe listOf("B" to 3, "C" to 1, "A" to 1)
    }

    @Test
    fun `equal counts are ordered by score`() {
        val ranked = BatchRecommendations.rank(listOf(listOf(media("Low", 10), media("High", 80))), emptyList())
        ranked.map { it.media.title } shouldBe listOf("High", "Low")
    }

    @Test
    fun `hidden titles and spelling variants of one title are merged or left out`() {
        val ranked = BatchRecommendations.rank(
            listOf(
                listOf(media("One-Punch Man"), media("In Library")),
                listOf(media("one punch man", provider = "jikan")),
            ),
            hiddenTitles = listOf("IN LIBRARY"),
        )
        ranked.map { it.media.title to it.count } shouldBe listOf("One-Punch Man" to 2)
    }

    @Test
    fun `one entry counts a title once`() {
        val ranked = BatchRecommendations.rank(listOf(listOf(media("A"), media("A", provider = "kitsu"))), emptyList())
        ranked.single().count shouldBe 1
    }
}
