package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.data.download.anime.model.EpisodeDownloadProgress
import eu.kanade.tachiyomi.data.download.anime.model.episodeProgressOf
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** While work is left, no bar reads 100%: it counts that work or has no number. */
class ProgressNeverStandsFullTest {

    private fun checking(completed: Int, total: Int) = LibraryUpdateProgress(completed, total, emptyList())

    private fun details(completed: Int, total: Int, checked: Int) = LibraryUpdateProgress(
        completed = completed,
        total = total,
        updatingTitles = emptyList(),
        phase = LibraryUpdatePhase.DETAILS,
        checkTotal = checked,
    )

    @Test
    fun `a count is finished only when there was something to count`() {
        isCountFinished(1, 1) shouldBe true
        isCountFinished(2, 3) shouldBe false
        isCountFinished(0, 0) shouldBe false
    }

    @Test
    fun `a full count has no number`() {
        checking(1, 1).fraction shouldBe null
        LibraryJobState(mangaUpdate = checking(1, 1)).updateFraction shouldBe null
    }

    @Test
    fun `details are counted on their own and named`() {
        val state = LibraryJobState(mangaUpdate = details(3, 25, checked = 1))

        state.updatePhase shouldBe LibraryUpdatePhase.DETAILS
        state.updateFraction shouldBe 3f / 25
    }

    @Test
    fun `the checking bar does not go back when the other update moves to its details`() {
        val before = LibraryJobState(mangaUpdate = checking(9, 10), animeUpdate = checking(2, 10))
        val after = before.copy(mangaUpdate = details(0, 25, checked = 10))

        after.updatePhase shouldBe LibraryUpdatePhase.CHECKING
        after.updateFraction shouldBe 0.6f
    }

    @Test
    fun `details give no time estimate`() {
        details(3, 25, checked = 1).withEstimateFrom(checking(1, 1)).estimatedEndAt shouldBe null
    }

    @Test
    fun `a restore with every entry done is finishing`() {
        val restore = RestoreProgress(isSync = false, current = 4, total = 4)

        restore.isFinishing shouldBe true
        restore.fraction shouldBe null
    }

    @Test
    fun `an episode download with nothing left to count is finishing`() {
        val finishing = EpisodeDownloadProgress(100, isFinishing = true)

        episodeProgressOf(progress = 100, conversion = null) shouldBe finishing
        episodeProgressOf(progress = 100, conversion = 1f) shouldBe finishing
        episodeProgressOf(progress = 100, conversion = 0.5f) shouldBe EpisodeDownloadProgress(50, isConverting = true)
        episodeProgressOf(progress = 99, conversion = null) shouldBe EpisodeDownloadProgress(99)
    }
}
