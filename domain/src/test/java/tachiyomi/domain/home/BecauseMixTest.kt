package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.related.model.RelatedKind

class BecauseMixTest {

    private fun candidate(title: String, kind: RelatedKind) = BecauseCandidate(title, title, kind)

    private val candidates = listOf(
        candidate("Liked it", RelatedKind.RECOMMENDATION),
        candidate("The manga", RelatedKind.SOURCE),
        candidate("Before", RelatedKind.PREQUEL),
        candidate("Show", RelatedKind.CURRENT),
        candidate("Show Season 2", RelatedKind.SEQUEL),
        candidate("Show Season 3", RelatedKind.SEQUEL),
        candidate("Specials", RelatedKind.SIDE_STORY),
    )

    private fun mix(done: Set<String> = emptySet(), excluded: Set<String> = emptySet(), limit: Int = 10) =
        BecauseMix.mix("Show", candidates, { it.title in done }, { it.title in excluded }, limit)

    @Test
    fun `the next season comes first, then prequels and side stories, adaptations and recommendations`() {
        mix() shouldBe listOf(
            BecauseItem("Show Season 2", BecauseLabel.SEQUEL),
            BecauseItem("Before", BecauseLabel.PREQUEL),
            BecauseItem("Specials", BecauseLabel.SIDE_STORY),
            BecauseItem("The manga", BecauseLabel.ADAPTATION),
            BecauseItem("Liked it", null),
        )
    }

    @Test
    fun `the first sequel not yet watched is the one offered`() {
        mix(done = setOf("Show Season 2"), limit = 1) shouldBe
            listOf(BecauseItem("Show Season 3", BecauseLabel.SEQUEL))
    }

    @Test
    fun `a next sequel that cannot be shown does not bring a later one forward`() {
        mix(excluded = setOf("Show Season 2"), limit = 1) shouldBe
            listOf(BecauseItem("Before", BecauseLabel.PREQUEL))
    }

    @Test
    fun `a title is listed once, the entry itself never`() {
        val twice = listOf(
            candidate("show", RelatedKind.RECOMMENDATION),
            candidate("Other", RelatedKind.SIDE_STORY),
            candidate("OTHER", RelatedKind.RECOMMENDATION),
        )

        BecauseMix.mix("Show", twice, { false }, { false }, 10) shouldBe
            listOf(BecauseItem("Other", BecauseLabel.SIDE_STORY))
    }

    @Test
    fun `the watched show under the service's own name is left out, by name or id`() {
        val found = BecauseMix.mix(
            "Watched Show",
            listOf(
                BecauseCandidate("here", "Its Other Name", RelatedKind.CURRENT, setOf("anilist:1")),
                BecauseCandidate("same name", "Its Other Name", RelatedKind.SIDE_STORY),
                BecauseCandidate("same id", "Short Name", RelatedKind.RECOMMENDATION, setOf("anilist:1")),
                BecauseCandidate("other", "The Movie", RelatedKind.SIDE_STORY, setOf("anilist:2")),
            ),
            { false },
            { false },
            10,
        )

        found shouldBe listOf(BecauseItem("other", BecauseLabel.SIDE_STORY))
    }

    @Test
    fun `one id under two names is listed once, with the more telling label`() {
        val found = BecauseMix.mix(
            "Show",
            listOf(
                BecauseCandidate("recommended", "Another name", RelatedKind.RECOMMENDATION, setOf("anilist:3")),
                BecauseCandidate("sequel", "Show 2", RelatedKind.SEQUEL, setOf("anilist:3")),
            ),
            { false },
            { false },
            10,
        )

        found shouldBe listOf(BecauseItem("sequel", BecauseLabel.SEQUEL))
    }
}
