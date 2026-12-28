package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.items.chapter.model.NoChaptersException
import tachiyomi.domain.items.episode.model.NoEpisodesException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * Decides when a library entry's link looks dead (the source moved the title), so the entry screen can
 * offer the Migrate flow. Session-only state, never deletes or heals anything.
 *
 * An entry only becomes dead when a fresh confirmation refresh also fails with a not-found error AND some
 * other entry of the same source refreshed fine in this session (the site itself is up).
 */
class DeadLinkTracker {

    data class Key(val isManga: Boolean, val entryId: Long)

    private val okEntriesBySource = ConcurrentHashMap<Pair<Boolean, Long>, MutableSet<Long>>()
    private val dead = ConcurrentHashMap.newKeySet<Key>()
    private val prompted = ConcurrentHashMap.newKeySet<Key>()

    /** A refresh succeeded: the entry is alive and the source is up. */
    fun recordSuccess(key: Key, sourceId: Long) {
        okEntriesBySource.getOrPut(key.isManga to sourceId) { ConcurrentHashMap.newKeySet() }.add(key.entryId)
        dead.remove(key)
        prompted.remove(key)
    }

    private val markedDead = MutableSharedFlow<Key>(extraBufferCapacity = 8)

    /** Emits when an entry was just marked dead, so an open entry screen can show the dialog right away. */
    val markedDeadEvents: SharedFlow<Key> = markedDead.asSharedFlow()

    fun isDead(key: Key) = key in dead

    /** True once per entry per session while the entry is dead. */
    fun consumePrompt(key: Key) = key in dead && prompted.add(key)

    fun hasOtherEntryOk(key: Key, sourceId: Long): Boolean =
        okEntriesBySource[key.isManga to sourceId].orEmpty().any { it != key.entryId }

    /**
     * Runs the silent confirmation refresh for a suspect entry. [refresh] must re-fetch details and
     * chapters fresh and throw on failure. Returns true if the entry was marked dead.
     */
    suspend fun confirm(key: Key, sourceId: Long, hadChapters: Boolean, refresh: suspend () -> Unit): Boolean {
        try {
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (!isNotFound(e, hadChapters) || !hasOtherEntryOk(key, sourceId)) return false
            markDead(key)
            return true
        }
        recordSuccess(key, sourceId)
        return false
    }

    enum class PageListOutcome {
        /** Transport/anti-bot/offline failure: nothing was refreshed, nothing marked, show the normal error. */
        NotSuspect,

        /** The entry was already dead: the dialog was requested again, nothing was refreshed. */
        AlreadyDead,

        /** The refresh and the retry worked: open the chapter silently. */
        Recovered,

        /** Dead evidence on the failure, the refresh or the retry: the entry was marked dead. */
        Dead,

        /** The refresh or the retry failed without dead evidence: show the normal error, not marked dead. */
        Failed,
    }

    /**
     * General rule for a failure while loading one chapter's page list (reader). Anything that is not a
     * transport, offline, anti-bot or server (5xx) problem is a "stale suspect": the stored entry may simply be
     * out of date (a 404, an extension saying "Refresh manga", a changed url...). A suspect is refreshed silently
     * ([refresh] re-fetches details and chapters and throws on failure), then the chapter is loaded once more
     * ([retry] re-resolves the chapter in the refreshed list and throws on failure). If that works nothing is
     * shown. Only [deadEvidence] on the refresh or the retry marks the entry dead; any other failure there is
     * reported as [PageListOutcome.Failed]. An unresolved host never refreshes: it follows the old-domain rule
     * ([unresolvedHostIsDead]) alone. An already dead entry skips the refresh and asks for the dialog again.
     */
    suspend fun handlePageListFailure(
        key: Key,
        sourceId: Long,
        error: Throwable,
        isOnline: () -> Boolean,
        unresolvedHostIsDead: suspend () -> Boolean,
        refresh: suspend () -> Unit,
        retry: suspend () -> Unit,
        deadEvidence: suspend (Throwable) -> Boolean = { isNotFound(it, hadChapters = false) },
    ): PageListOutcome {
        val unknownHost = isUnknownHost(error)
        if (!isOnline()) {
            log { "decision: device offline, no refresh, not dead" }
            return PageListOutcome.NotSuspect
        }
        if (!unknownHost && !isStaleSuspect(error)) {
            log { "decision: ${failureClass(error)} is a transport/anti-bot/server error, no refresh, not dead" }
            return PageListOutcome.NotSuspect
        }
        if (reportFailureOnDead(key)) {
            log { "decision: entry already dead, dialog again without refresh" }
            return PageListOutcome.AlreadyDead
        }
        if (unknownHost) {
            val dead = try {
                unresolvedHostIsDead()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                false
            }
            if (!dead) {
                log { "decision: host does not resolve but is not proven moved, not dead" }
                return PageListOutcome.NotSuspect
            }
            markDead(key)
            log { "decision: host moved and the source host resolves, marked dead" }
            return PageListOutcome.Dead
        }

        log { "stale suspect (${failureClass(error)}), refresh start" }
        try {
            refresh()
            log { "refresh ok, retry start" }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log { "refresh failed: ${failureClass(e)}" }
            return afterFailure(key, e, deadEvidence)
        }
        try {
            retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log { "retry failed: ${failureClass(e)}" }
            return afterFailure(key, e, deadEvidence)
        }
        recordSuccess(key, sourceId)
        log { "retry ok, decision: recovered silently, no dialog" }
        return PageListOutcome.Recovered
    }

    private suspend fun afterFailure(
        key: Key,
        e: Throwable,
        deadEvidence: suspend (Throwable) -> Boolean,
    ): PageListOutcome {
        val dead = try {
            deadEvidence(e)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            false
        }
        if (!dead) {
            log { "decision: not dead evidence, normal error, not marked dead" }
            return PageListOutcome.Failed
        }
        markDead(key)
        log { "decision: dead evidence, marked dead" }
        return PageListOutcome.Dead
    }

    private fun log(message: () -> String) = logcat(LogPriority.WARN, tag = "DeadLink") { "reader: ${message()}" }

    /**
     * Confirmation for a request that failed because a host did not resolve. Only counts when the stored URL
     * points at another host than the source's current one ([failingHost] != [currentHost], so the source moved
     * domains) AND the current host resolves right now ([currentHostResolves]), which also proves the device is
     * online. Offline, DNS outages, relative URLs (the failing host is the current one) never mark dead.
     */
    suspend fun confirmUnresolvedHost(
        key: Key,
        failingHost: String?,
        currentHost: String?,
        currentHostResolves: suspend () -> Boolean,
    ): Boolean {
        if (!hostMovedAndSourceResolves(failingHost, currentHost, currentHostResolves)) return false
        markDead(key)
        return true
    }

    suspend fun hostMovedAndSourceResolves(
        failingHost: String?,
        currentHost: String?,
        currentHostResolves: suspend () -> Boolean,
    ): Boolean {
        if (failingHost == null || currentHost == null || sameHost(failingHost, currentHost)) return false
        return try {
            currentHostResolves()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * A chapter open failed on an entry that is already dead: ask the entry screen for the dialog again, with no
     * new confirmation. Returns false (and emits nothing) if the entry is not dead.
     */
    fun reportFailureOnDead(key: Key): Boolean {
        if (key !in dead) return false
        markedDead.tryEmit(key)
        return true
    }

    private fun markDead(key: Key) {
        logcat(LogPriority.WARN, tag = "DeadLink") { "marked dead $key" }
        dead.add(key)
        markedDead.tryEmit(key)
    }

    companion object {
        val instance = DeadLinkTracker()

        /** True when [e] or one of its causes is a failed DNS lookup. */
        fun isUnknownHost(e: Throwable): Boolean = generateSequence(e) { it.cause }.any { it is UnknownHostException }

        /** Lower-case host of an absolute [url], or null for a relative or unparsable one. */
        fun hostOf(url: String?): String? = runCatching { URI(url!!.trim()).host?.lowercase() }.getOrNull()

        private fun sameHost(a: String, b: String) = a.removePrefix("www.") == b.removePrefix("www.")

        private fun causes(e: Throwable) = generateSequence(e) { it.cause }.take(8)

        private fun failureClass(e: Throwable) = "${e::class.java.name}:${e.message}"

        /**
         * True for failures that say nothing about a stale entry: cancellation, timeouts, refused/reset
         * connections, TLS errors, Cloudflare/anti-bot, 403/429 and 5xx. (Offline is checked by the caller.)
         */
        fun isTransportFailure(e: Throwable): Boolean = causes(e).any { t ->
            when (t) {
                is CancellationException, is java.io.InterruptedIOException, is java.net.SocketException,
                is java.net.SocketTimeoutException, is java.net.NoRouteToHostException,
                is javax.net.ssl.SSLException, is java.io.EOFException, is java.net.ProtocolException,
                -> true

                is HttpException -> t.code == 403 || t.code == 429 || t.code in 500..599

                else -> {
                    val text = (t::class.java.simpleName + " " + t.message).lowercase()
                    "cloudflare" in text || "captcha" in text || "anti-bot" in text || "challenge" in text ||
                        t.message == "Canceled"
                }
            }
        }

        /** Not a transport problem (and not an unresolved host): the stored entry may just be stale. */
        fun isStaleSuspect(e: Throwable): Boolean = !isTransportFailure(e) && !isUnknownHost(e)

        /** Only "gone" answers count; timeouts, Cloudflare/403, 5xx and network errors never do. */
        fun isNotFound(e: Throwable, hadChapters: Boolean): Boolean = when (e) {
            is HttpException -> e.code == 404 || e.code == 410
            is NoChaptersException, is NoEpisodesException -> hadChapters
            else -> false
        }
    }
}
