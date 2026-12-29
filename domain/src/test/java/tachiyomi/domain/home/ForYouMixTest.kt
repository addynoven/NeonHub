package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

class ForYouMixTest {

    private fun candidate(kind: ForYouKind, source: Long, name: String, strength: Double = 1.0) =
        ForYouCandidate(kind, false, source, "$kind:$source:$name", listOf(name), strength = strength)

    private val many = buildList {
        repeat(8) { add(candidate(ForYouKind.AUTHOR, 1, "a$it", strength = 10.0)) }
        repeat(4) { add(candidate(ForYouKind.GENRE, 1, "g$it", strength = 5.0)) }
        repeat(4) { add(candidate(ForYouKind.BECAUSE, 2, "b$it")) }
        repeat(4) { add(candidate(ForYouKind.AUTHOR, 3, "c$it")) }
    }

    @Test
    fun `the same kind is never twice in a row while another is left`() {
        val ordered = ForYouMix.order(many, seed = 7)

        ordered.shouldContainExactlyInAnyOrder(many)
        ordered.indices.drop(1).forEach { index ->
            val kind = ordered[index].kind
            val othersLeft = ordered.drop(index).any { it.kind != ordered[index - 1].kind }
            if (othersLeft) kind shouldNotBe ordered[index - 1].kind
        }
    }

    @Test
    fun `one extension does not fill the start of the list`() {
        val start = ForYouMix.order(many, seed = 7).take(9)

        (start.count { it.source == 1L } <= 5) shouldBe true
    }

    @Test
    fun `the same seed gives the same order, another seed a new one`() {
        ForYouMix.order(many, seed = 7) shouldBe ForYouMix.order(many, seed = 7)
        ForYouMix.order(many, seed = 7) shouldNotBe ForYouMix.order(many, seed = 8)
    }

    @Test
    fun `the next row does not repeat the kind of the last one placed`() {
        val last = candidate(ForYouKind.AUTHOR, 9, "placed")

        ForYouMix.order(many, seed = 7, placed = listOf(last)).first().kind shouldNotBe ForYouKind.AUTHOR
    }
}
