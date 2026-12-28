package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ContinueChoiceTest {

    private val chapter = HistoryItem(isAnime = false, entryId = 1, itemId = 10, readAt = 100, finished = false)
    private val episode = HistoryItem(isAnime = true, entryId = 1, itemId = 20, readAt = 200, finished = false)

    @Test
    fun `the last thing read or watched is resumed`() = runTest {
        ContinueChoice.choose(listOf(chapter, episode)) { null } shouldBe ContinueTarget(episode, 20, isNext = false)
    }

    @Test
    fun `a finished one gives the next`() = runTest {
        val done = episode.copy(finished = true)

        ContinueChoice.choose(listOf(chapter, done)) { 21 } shouldBe ContinueTarget(done, 21, isNext = true)
    }

    @Test
    fun `a title with nothing left gives way to the one before`() = runTest {
        val done = episode.copy(finished = true)
        // An older unfinished episode of the same title does not count: the title's latest history decides
        val older = episode.copy(itemId = 19, readAt = 150)

        ContinueChoice.choose(listOf(chapter, done, older)) { null } shouldBe ContinueTarget(chapter, 10, false)
        ContinueChoice.choose(listOf(done)) { null } shouldBe null
    }

    @Test
    fun `minutes left come from real progress only`() {
        ContinueChoice.minutesLeft(secondMillis = 60_000, totalMillis = 150_000) shouldBe 2
        ContinueChoice.minutesLeft(secondMillis = 0, totalMillis = 150_000) shouldBe null
        ContinueChoice.minutesLeft(secondMillis = 60_000, totalMillis = 0) shouldBe null
    }
}
