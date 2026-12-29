package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TagScoreTest {

    // 40 stored titles: all are "Action", 4 of them "Time travel"
    private val stored = List(40) { if (it < 4) listOf("Action", "Time travel") else listOf("Action") }

    @Test
    fun `a tag found on everything scores about zero and is not suggested`() {
        // Read far more often than the other tag, but no more than by chance
        val read = stored.take(4) + stored.takeLast(2)

        TagScore.suggest(read, stored).map { it.tag } shouldBe listOf("Time travel")
        TagScore.suggest(stored.takeLast(8), stored).shouldBeEmpty()
    }

    @Test
    fun `the score is the share in the reading minus the share of all titles`() {
        val suggestion = TagScore.suggest(stored.take(4) + stored.takeLast(4), stored).single()

        suggestion.readCount shouldBe 4
        suggestion.score shouldBe 0.5 - 0.1
    }

    @Test
    fun `too little data says nothing`() {
        TagScore.suggest(stored.take(4), stored).shouldBeEmpty()
        TagScore.suggest(stored.take(6), stored.take(10)).shouldBeEmpty()
    }
}
