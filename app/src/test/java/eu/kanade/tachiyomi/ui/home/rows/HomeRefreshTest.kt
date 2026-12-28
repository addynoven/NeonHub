package eu.kanade.tachiyomi.ui.home.rows

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class HomeRefreshTest {

    private var refreshing = false

    @Test
    fun `it lasts until the slowest row is over`() = runTest {
        val slow = CompletableDeferred<Unit>()
        launch { refreshHome(listOf({}, { slow.await() })) { refreshing = it } }
        testScheduler.advanceTimeBy(5_000)
        runCurrent()
        refreshing shouldBe true

        slow.complete(Unit)
        advanceUntilIdle()
        refreshing shouldBe false
    }

    @Test
    fun `a row that throws still ends it`() = runTest {
        refreshHome(listOf({ error("down") })) { refreshing = it }

        refreshing shouldBe false
    }

    @Test
    fun `it ends with no rows to fetch`() = runTest {
        refreshHome(emptyList()) { refreshing = it }

        refreshing shouldBe false
    }
}
