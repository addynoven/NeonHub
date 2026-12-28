package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HomeRowOrderTest {

    private val banner = HomeRowKeys.spec(HomeRowType.CONTINUE)
    private val because = HomeRowKeys.spec(HomeRowType.BECAUSE)
    private val author = HomeRowKeys.spec(HomeRowType.AUTHOR, 1, person = "Mo Mo")
    private val popular = HomeRowKeys.spec(HomeRowType.POPULAR, 1).copy(position = 0)
    private val automatic = listOf(author, because, banner)

    @Test
    fun `the banner and because lead, added rows follow and author rows come last`() {
        HomeRowOrder.order(automatic, listOf(popular)) shouldBe listOf(banner, because, popular, author)
    }

    @Test
    fun `a hidden automatic row and a dismissed tag stay gone`() {
        val stored = listOf(
            because.copy(hidden = true),
            HomeRowKeys.spec(HomeRowType.TAG, 1, person = "Action").copy(hidden = true),
        )

        HomeRowOrder.order(automatic, stored).map { it.key } shouldBe listOf(banner.key, author.key)
    }

    @Test
    fun `the order the user left is kept and a new row goes below it`() {
        val moved = HomeRowOrder.positioned(listOf(popular, author, banner, because))
        val latest = HomeRowKeys.spec(HomeRowType.LATEST, 1).copy(position = HomeRowOrder.nextPosition(moved))

        HomeRowOrder.order(automatic, moved + latest).map { it.key } shouldBe
            listOf(popular.key, author.key, banner.key, because.key, latest.key)
    }
}
