package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class ForYouShowTest {

    private val history = listOf(
        title(1, "Harbor Song", author = "Ada Vale"),
        title(2, "Tin Orchard", author = "Ada Vale"),
        title(3, "Kept One", favorite = true, lastRead = 0),
        title(4, "Quiet Vault", secret = true),
    )

    private fun author(source: Long, name: String) = ForYouCandidate(
        ForYouKind.AUTHOR,
        false,
        source,
        HomeRowKeys.of(HomeRowType.AUTHOR, source, person = name),
        listOf(name),
    )

    private val first = author(1, "Ada Vale")
    private val second = author(2, "Bo Reed")

    private fun show(
        saved: List<ForYouSaved>,
        candidates: List<ForYouCandidate> = listOf(first, second),
        titles: List<HomeTitle> = history,
        hidden: Set<String> = emptySet(),
        top: ForYouTop = ForYouTop(),
        allows: (ForYouCard) -> Boolean = { true },
    ): List<ForYouRow> = runBlocking {
        ForYouShow.rows(saved, candidates, ForYouFacts(titles, NOW), hidden, top) { allows(it) }
    }

    private fun saved(candidate: ForYouCandidate, position: Long, cards: List<ForYouCard>) =
        ForYouSaved(candidate.key, position, NOW, cards = cards)

    private fun List<ForYouRow>.titles() = map { row -> row.cards.map { it.title } }

    @Test
    fun `read, library and secret titles are left out`() {
        val found = listOf(
            card("Harbor Song", source = 9),
            card("Renamed", url = "/title/2"),
            card("Kept One"),
            card("[Group] Quiet Vault"),
        ) + cards("New", 4)

        show(listOf(saved(first, 0, found))).titles() shouldBe listOf(List(4) { "New $it" })
    }

    @Test
    fun `a title appears once, also under another extension, address or gallery tag`() {
        val one = cards("Alpha") + card("Shared Tale", source = 1)
        val two = listOf(card("Shared Tale [English]", source = 2), card("Same address", url = "/found/Alpha 0")) +
            cards("Beta", source = 2)

        val rows = show(listOf(saved(first, 0, one), saved(second, 1, two)))

        rows[1].cards.map { it.title } shouldBe List(8) { "Beta $it" }
    }

    @Test
    fun `a row and titles of the top part are not repeated`() {
        val top = ForYouTop(keys = setOf(first.topKey), cards = listOf(card("Beta 0", source = 5)))
        val rows = show(
            listOf(saved(first, 0, cards("Alpha")), saved(second, 1, cards("Beta", source = 2))),
            top = top,
        )

        rows.map { it.candidate } shouldBe listOf(second)
        rows.single().cards.first().title shouldBe "Beta 1"
    }

    @Test
    fun `a row with fewer than four titles left is not shown`() {
        show(listOf(saved(first, 0, cards("Alpha", 3)))).shouldBeEmpty()
    }

    @Test
    fun `a switch turned after preparing works at once`() {
        val rows = listOf(saved(first, 0, cards("Alpha", 4) + cards("Beta", 4).map { it.copy(adult = true) }))

        show(rows).single().cards.size shouldBe 8
        show(rows, allows = { !it.adult }).single().cards.size shouldBe 4
        show(rows, allows = { false }).shouldBeEmpty()
    }

    @Test
    fun `a hidden row stays away until it is brought back`() {
        val rows = listOf(saved(first, 0, cards("Alpha")))

        show(rows, hidden = setOf(first.key)).shouldBeEmpty()
        show(rows).size shouldBe 1
    }

    @Test
    fun `a row whose reason is gone, or which has no place, is not shown`() {
        show(listOf(saved(first, 0, cards("Alpha"))), candidates = listOf(second)).shouldBeEmpty()
        show(listOf(ForYouSaved(first.key, null, NOW, cards = cards("Alpha")))).shouldBeEmpty()
    }

    @Test
    fun `left halfway shows the started titles, also from the library`() {
        val old = List(4) { title(it + 1L, lastRead = NOW - (90 + it) * DAY, favorite = it == 0) }
        val candidate = ForYouCandidates.build(old, NOW).single { it.kind == ForYouKind.HALFWAY }

        val row = show(listOf(ForYouSaved(candidate.key, 0, NOW)), listOf(candidate), old).single()

        row.cards.map { it.entryId } shouldBe listOf(1L, 2L, 3L, 4L)
    }

    @Test
    fun `rows above the last one seen do not appear under the user`() {
        val rows = show(listOf(saved(first, 0, cards("Alpha")), saved(second, 1, cards("Beta", source = 2))))

        ForYouStable.merge(listOf(second.key), second.key, rows).map { it.key } shouldBe listOf(second.key)
        ForYouStable.merge(listOf(first.key), first.key, rows).map { it.key } shouldBe listOf(first.key, second.key)
        ForYouStable.merge(emptyList(), null, rows) shouldBe rows
    }
}
