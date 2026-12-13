package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.chapter.model.NoChaptersException
import java.io.IOException
import java.net.SocketTimeoutException

class DeadLinkTrackerTest {
    private val tracker = DeadLinkTracker()
    private val entry = DeadLinkTracker.Key(isManga = true, entryId = 1)
    private val other = DeadLinkTracker.Key(isManga = true, entryId = 2)
    private val source = 10L

    @Test
    fun onlyNotFoundErrorsCount() {
        assertTrue(DeadLinkTracker.isNotFound(HttpException(404), hadChapters = false))
        assertTrue(DeadLinkTracker.isNotFound(HttpException(410), hadChapters = false))
        listOf(403, 429, 500, 502, 503, 522).forEach {
            assertFalse(DeadLinkTracker.isNotFound(HttpException(it), hadChapters = true), "HTTP $it")
        }
        assertFalse(DeadLinkTracker.isNotFound(SocketTimeoutException(), hadChapters = true))
        assertFalse(DeadLinkTracker.isNotFound(IOException("network"), hadChapters = true))
    }

    @Test
    fun emptyChapterListOnlyCountsWhenEntryHadChapters() {
        assertTrue(DeadLinkTracker.isNotFound(NoChaptersException(), hadChapters = true))
        assertFalse(DeadLinkTracker.isNotFound(NoChaptersException(), hadChapters = false))
    }

    @Test
    fun successfulConfirmationRefreshShowsNothingAndClearsState() = runTest {
        tracker.recordSuccess(other, source)
        assertFalse(tracker.confirm(entry, source, hadChapters = true) {})
        assertFalse(tracker.isDead(entry))
        assertFalse(tracker.consumePrompt(entry))
    }

    @Test
    fun failedConfirmationMarksDeadOnlyWhenAnotherEntryOfTheSourceIsOk() = runTest {
        val notFound: suspend () -> Unit = { throw HttpException(404) }
        assertFalse(tracker.confirm(entry, source, true, notFound))
        assertFalse(tracker.isDead(entry))

        // The entry itself being ok earlier does not prove the site is up for it
        tracker.recordSuccess(entry, source)
        assertFalse(tracker.confirm(entry, source, true, notFound))

        // An ok entry of a different source does not count either
        tracker.recordSuccess(other, source + 1)
        assertFalse(tracker.confirm(entry, source, true, notFound))

        tracker.recordSuccess(other, source)
        assertTrue(tracker.confirm(entry, source, true, notFound))
        assertTrue(tracker.isDead(entry))
    }

    @Test
    fun confirmationFailingWithNonNotFoundNeverMarksDead() = runTest {
        tracker.recordSuccess(other, source)
        assertFalse(tracker.confirm(entry, source, true) { throw HttpException(503) })
        assertFalse(tracker.confirm(entry, source, true) { throw SocketTimeoutException() })
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun promptIsShownOncePerSessionAndSuccessResetsDeadState() = runTest {
        tracker.recordSuccess(other, source)
        tracker.confirm(entry, source, true) { throw HttpException(404) }
        assertTrue(tracker.consumePrompt(entry))
        assertFalse(tracker.consumePrompt(entry))
        assertTrue(tracker.isDead(entry))

        tracker.recordSuccess(entry, source)
        assertFalse(tracker.isDead(entry))
        assertFalse(tracker.consumePrompt(entry))
    }
}
