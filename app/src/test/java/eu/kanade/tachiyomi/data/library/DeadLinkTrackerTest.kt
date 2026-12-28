package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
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
        val job =
            launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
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

    private suspend fun page(
        error: Throwable,
        online: Boolean = true,
        hostDead: Boolean = false,
        refresh: suspend () -> Unit = {},
        retry: suspend () -> Unit = {},
        deadEvidence: suspend (Throwable) -> Boolean = { DeadLinkTracker.isNotFound(it, hadChapters = false) },
        key: DeadLinkTracker.Key = entry,
    ) = tracker.handlePageListFailure(
        key = key,
        sourceId = source,
        error = error,
        isOnline = { online },
        unresolvedHostIsDead = { hostDead },
        refresh = refresh,
        retry = retry,
        deadEvidence = deadEvidence,
    )

    @Test
    fun refreshManga_staleSuspect_refreshesThenRetriesAndOpensSilently() = runTest {
        val steps = mutableListOf<String>()
        val outcome = page(
            IllegalStateException("Refresh manga"),
            refresh = { steps += "refresh" },
            retry = { steps += "retry" },
        )
        assertEquals(DeadLinkTracker.PageListOutcome.Recovered, outcome)
        assertEquals(listOf("refresh", "retry"), steps)
        assertFalse(tracker.isDead(entry))
        assertFalse(tracker.consumePrompt(entry))
    }

    @Test
    fun refreshManga_retry404_marksDeadAndEmitsOnce() = runTest {
        val events = mutableListOf<DeadLinkTracker.Key>()
        val job =
            launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
        val outcome = page(IllegalStateException("Refresh manga"), retry = { throw HttpException(404) })
        assertEquals(DeadLinkTracker.PageListOutcome.Dead, outcome)
        assertEquals(listOf(entry), events)
        assertTrue(tracker.consumePrompt(entry))
        assertFalse(tracker.consumePrompt(entry))
        job.cancel()
    }

    @Test
    fun plain404_isAlsoStaleSuspectAndRetryOkIsSilent() = runTest {
        assertEquals(DeadLinkTracker.PageListOutcome.Recovered, page(HttpException(404)))
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun refresh404_marksDead() = runTest {
        val outcome = page(IllegalStateException("Refresh manga"), refresh = { throw HttpException(410) })
        assertEquals(DeadLinkTracker.PageListOutcome.Dead, outcome)
        assertTrue(tracker.isDead(entry))
    }

    @Test
    fun retryFailingWithOtherErrorShowsNormalErrorAndNeverMarksDead() = runTest {
        listOf<Throwable>(
            IllegalStateException("something else"),
            SocketTimeoutException(),
            HttpException(403),
            HttpException(503),
            IOException("x"),
        ).forEach {
            assertEquals(
                DeadLinkTracker.PageListOutcome.Failed,
                page(IllegalStateException("Refresh manga"), retry = { throw it }),
            )
        }
        assertFalse(
            page(IllegalStateException("Refresh manga"), refresh = { throw SocketTimeoutException() }) ==
                DeadLinkTracker.PageListOutcome.Dead,
        )
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun transportAndAntiBotFailuresNeverRefreshOrMarkDead() = runTest {
        val errors = listOf<Throwable>(
            SocketTimeoutException(), java.net.ConnectException("Connection refused"),
            java.net.SocketException("Connection reset"), javax.net.ssl.SSLHandshakeException("tls"),
            HttpException(403), HttpException(429), HttpException(500), HttpException(503), HttpException(522),
            IOException("Cloudflare bypass failed"), IOException(null, RuntimeException("Cloudflare challenge")),
            IOException("Canceled"),
        )
        errors.forEach {
            var touched = false
            val outcome = page(it, refresh = { touched = true }, retry = { touched = true })
            assertEquals(DeadLinkTracker.PageListOutcome.NotSuspect, outcome, it.toString())
            assertFalse(touched, it.toString())
        }
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun offlineNeverRefreshesOrMarksDead() = runTest {
        listOf<Throwable>(IllegalStateException("Refresh manga"), HttpException(404), UnknownHostException()).forEach {
            var touched = false
            val outcome = page(it, online = false, hostDead = true, refresh = { touched = true }, retry = {
                touched =
                    true
            })
            assertEquals(DeadLinkTracker.PageListOutcome.NotSuspect, outcome)
            assertFalse(touched)
        }
        assertFalse(tracker.isDead(entry))
    }

    @Test
    fun unresolvedHostRuleIsUnchangedAndNeverRefreshes() = runTest {
        var touched = false
        val notMoved = page(UnknownHostException(), hostDead = false, refresh = { touched = true })
        assertEquals(DeadLinkTracker.PageListOutcome.NotSuspect, notMoved)
        assertFalse(tracker.isDead(entry))
        val moved = page(IOException(null, UnknownHostException()), hostDead = true, refresh = { touched = true })
        assertEquals(DeadLinkTracker.PageListOutcome.Dead, moved)
        assertTrue(tracker.isDead(entry))
        assertFalse(touched)
    }

    @Test
    fun deadEntrySkipsTheRefreshAndAsksForTheDialogEveryTime() = runTest {
        page(HttpException(404), retry = { throw HttpException(404) })
        assertTrue(tracker.isDead(entry))
        val events = mutableListOf<DeadLinkTracker.Key>()
        val job =
            launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
        repeat(3) {
            var touched = false
            val outcome = page(IllegalStateException("Refresh manga"), refresh = { touched = true })
            assertEquals(DeadLinkTracker.PageListOutcome.AlreadyDead, outcome)
            assertFalse(touched)
        }
        assertEquals(listOf(entry, entry, entry), events)
        // Offline on a dead entry is not a reason for the dialog
        assertEquals(DeadLinkTracker.PageListOutcome.NotSuspect, page(SocketTimeoutException()))
        assertEquals(3, events.size)
        job.cancel()
    }

    @Test
    fun retryUnknownHostOfRefreshedChapterCountsAsDeadEvidenceOnlyWhenHostMoved() = runTest {
        val outcome = page(
            IllegalStateException("Refresh manga"),
            retry = { throw UnknownHostException() },
            deadEvidence = { DeadLinkTracker.isUnknownHost(it) },
        )
        assertEquals(DeadLinkTracker.PageListOutcome.Dead, outcome)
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
        page(HttpException(404), retry = { throw HttpException(404) })

        val events = mutableListOf<DeadLinkTracker.Key>()
        val job =
            launch(UnconfinedTestDispatcher(testScheduler)) { tracker.markedDeadEvents.collect { events.add(it) } }
        repeat(3) { assertTrue(tracker.reportFailureOnDead(entry)) }
        assertTrue(events == listOf(entry, entry, entry))
        assertTrue(tracker.isDead(entry))

        tracker.recordSuccess(entry, source)
        assertFalse(tracker.reportFailureOnDead(entry))
        assertTrue(events.size == 3)
        job.cancel()
    }
}
