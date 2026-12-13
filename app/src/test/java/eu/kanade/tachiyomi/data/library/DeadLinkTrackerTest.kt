package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.chapter.model.NoChaptersException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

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

    // Reader page-list failures use the same confirm: refresh, then retry the chapter, hadChapters = false
    @Test
    fun readerNotFoundOnPageListCountsButTimeoutAndCloudflareDoNot() {
        assertTrue(DeadLinkTracker.isNotFound(HttpException(404), hadChapters = false))
        assertTrue(DeadLinkTracker.isNotFound(HttpException(410), hadChapters = false))
        assertFalse(DeadLinkTracker.isNotFound(SocketTimeoutException(), hadChapters = false))
        assertFalse(DeadLinkTracker.isNotFound(HttpException(403), hadChapters = false))
        assertFalse(DeadLinkTracker.isNotFound(HttpException(503), hadChapters = false))
    }

    @Test
    fun readerRetrySuccessShowsNoDialog() = runTest {
        tracker.recordSuccess(other, source)
        var retried = false
        assertFalse(tracker.confirm(entry, source, hadChapters = false) { retried = true })
        assertTrue(retried)
        assertFalse(tracker.isDead(entry))
        assertFalse(tracker.consumePrompt(entry))
    }

    @Test
    fun readerRetryFailingWithNotFoundMarksDeadAndEmitsOnce() = runTest {
        tracker.recordSuccess(other, source)
        val events = mutableListOf<DeadLinkTracker.Key>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
        assertTrue(tracker.confirm(entry, source, hadChapters = false) { throw HttpException(404) })
        assertTrue(events == listOf(entry))
        assertTrue(tracker.consumePrompt(entry))
        assertFalse(tracker.consumePrompt(entry))
        job.cancel()
    }

    @Test
    fun readerRetryFailingWithCloudflareOrWithoutOkSiblingNeverMarksDead() = runTest {
        assertFalse(tracker.confirm(entry, source, hadChapters = false) { throw HttpException(404) })
        tracker.recordSuccess(other, source)
        assertFalse(tracker.confirm(entry, source, hadChapters = false) { throw HttpException(403) })
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun refreshOkButRetryNotFoundMarksDeadWithoutAnyOtherEntry() = runTest {
        assertTrue(tracker.confirmAfterRefresh(entry, source, refresh = {}, retry = { throw HttpException(404) }))
        assertTrue(tracker.isDead(entry))
        assertTrue(tracker.consumePrompt(entry))
        assertFalse(tracker.consumePrompt(entry))
    }

    @Test
    fun refreshOkAndRetryOkIsNotDead() = runTest {
        assertFalse(tracker.confirmAfterRefresh(entry, source, refresh = {}, retry = {}))
        assertFalse(tracker.isDead(entry))
        assertFalse(tracker.consumePrompt(entry))
    }

    @Test
    fun refreshOkButRetryTimeoutOrCloudflareNeverMarksDead() = runTest {
        listOf<Throwable>(SocketTimeoutException(), HttpException(403), HttpException(503), IOException("x"))
            .forEach { err ->
                assertFalse(tracker.confirmAfterRefresh(entry, source, refresh = {}, retry = { throw err }))
            }
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun refreshNotFoundAfterPageListNotFoundMarksDeadButOtherRefreshErrorsDoNot() = runTest {
        assertFalse(
            tracker.confirmAfterRefresh(entry, source, refresh = { throw SocketTimeoutException() }, retry = {}),
        )
        assertFalse(tracker.confirmAfterRefresh(entry, source, refresh = { throw HttpException(503) }, retry = {}))
        assertFalse(tracker.isDead(entry))
        assertTrue(tracker.confirmAfterRefresh(entry, source, refresh = { throw HttpException(404) }, retry = {}))
        assertTrue(tracker.isDead(entry))
    }

    @Test
    fun unknownHostIsFoundInTheCauseChainAndHostsParse() {
        assertTrue(DeadLinkTracker.isUnknownHost(IOException(null, UnknownHostException())))
        assertFalse(DeadLinkTracker.isUnknownHost(SocketTimeoutException()))
        assertTrue(DeadLinkTracker.hostOf("https://Old.Example.com/manga/x") == "old.example.com")
        assertTrue(DeadLinkTracker.hostOf("/manga/x") == null)
    }

    @Test
    fun unresolvedOldHostMarksDeadOnlyWhenCurrentHostResolves() = runTest {
        assertTrue(tracker.confirmUnresolvedHost(entry, "old.site", "new.site") { true })
        assertTrue(tracker.isDead(entry))
    }

    @Test
    fun unresolvedHostNeverMarksDeadOfflineOrWhenItIsTheCurrentHost() = runTest {
        // Offline / DNS outage: the current host does not resolve either
        assertFalse(tracker.confirmUnresolvedHost(entry, "old.site", "new.site") { false })
        assertFalse(tracker.confirmUnresolvedHost(entry, "old.site", "new.site") { throw UnknownHostException() })
        // Relative URL or the source's own host: the site itself is down, not moved
        assertFalse(tracker.confirmUnresolvedHost(entry, null, "new.site") { true })
        assertFalse(tracker.confirmUnresolvedHost(entry, "new.site", "new.site") { true })
        assertFalse(tracker.confirmUnresolvedHost(entry, "www.new.site", "new.site") { true })
        assertFalse(tracker.confirmUnresolvedHost(entry, "old.site", null) { true })
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun deadEntryAsksForTheDialogOnEveryFailedOpenUntilASuccessClearsIt() = runTest {
        assertFalse(tracker.reportFailureOnDead(entry))
        assertTrue(tracker.confirmAfterRefresh(entry, source, refresh = {}, retry = { throw HttpException(404) }))

        val events = mutableListOf<DeadLinkTracker.Key>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
        repeat(3) { assertTrue(tracker.reportFailureOnDead(entry)) }
        assertTrue(events == listOf(entry, entry, entry))
        assertTrue(tracker.isDead(entry))

        tracker.recordSuccess(entry, source)
        assertFalse(tracker.reportFailureOnDead(entry))
        assertTrue(events.size == 3)
        job.cancel()
    }
}
