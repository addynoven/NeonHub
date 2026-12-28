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
    fun `a finished one with nothing next stays as finished`() = runTest {
        val done = episode.copy(finished = true)

        ContinueChoice.choose(listOf(chapter, done)) { null } shouldBe
            ContinueTarget(done, 20, isNext = false, isFinished = true)
        ContinueChoice.choose(emptyList()) { null } shouldBe null
    }

    @Test
    fun `the newest wins over an older unfinished one`() = runTest {
        val done = episode.copy(finished = true)
        val older = episode.copy(itemId = 19, readAt = 150)

        ContinueChoice.choose(listOf(chapter, older, done)) { null }?.history shouldBe done
    }

    @Test
    fun `a seen episode watched again and left partway is resumed`() = runTest {
        val partway = ContinueChoice.leftPartway(secondMillis = 60_000, totalMillis = 150_000, seenFraction = 0.85f)
        val again = episode.copy(finished = !partway)

        ContinueChoice.choose(listOf(again)) { 21 } shouldBe ContinueTarget(again, 20, isNext = false)
    }

    @Test
    fun `a position at the start or past the seen point is not partway`() {
        ContinueChoice.leftPartway(secondMillis = 0, totalMillis = 150_000, seenFraction = 0.85f) shouldBe false
        ContinueChoice.leftPartway(secondMillis = 140_000, totalMillis = 150_000, seenFraction = 0.85f) shouldBe false
        ContinueChoice.leftPartway(secondMillis = 60_000, totalMillis = 0, seenFraction = 0.85f) shouldBe false
    }

    @Test
    fun `minutes left come from real progress only`() {
        ContinueChoice.minutesLeft(secondMillis = 60_000, totalMillis = 150_000) shouldBe 2
        ContinueChoice.minutesLeft(secondMillis = 0, totalMillis = 150_000) shouldBe null
        ContinueChoice.minutesLeft(secondMillis = 60_000, totalMillis = 0) shouldBe null
    }
}
