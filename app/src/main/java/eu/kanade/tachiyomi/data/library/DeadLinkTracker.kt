package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import tachiyomi.domain.items.chapter.model.NoChaptersException
import tachiyomi.domain.items.episode.model.NoEpisodesException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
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

    /**
     * Confirmation for a failure on one chapter's page list (reader). [refresh] re-fetches details and chapters
     * fresh, [retry] loads the chapter again; both throw on failure. The page list already answered not-found,
     * so a second not-found, from the refresh or from the retry, means the server is up and the title is gone:
     * the entry is marked dead without needing another entry of the source. Timeouts, Cloudflare/403 and 5xx on
     * either step never mark it. Returns true if the entry was marked dead.
     */
    suspend fun confirmAfterRefresh(
        key: Key,
        sourceId: Long,
        refresh: suspend () -> Unit,
        retry: suspend () -> Unit,
    ): Boolean {
        try {
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, tag = "DeadLink") { "refresh failed: ${e::class.java.name}: ${e.message}" }
            if (!isNotFound(e, hadChapters = false)) return false
            markDead(key)
            return true
        }
        try {
            retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, tag = "DeadLink") { "retry failed: ${e::class.java.name}: ${e.message}" }
            if (!isNotFound(e, hadChapters = false)) return false
            markDead(key)
            return true
        }
        recordSuccess(key, sourceId)
        return false
    }

    private fun markDead(key: Key) {
        logcat(LogPriority.WARN, tag = "DeadLink") { "marked dead $key" }
        dead.add(key)
        markedDead.tryEmit(key)
    }

    companion object {
        val instance = DeadLinkTracker()

        /** Only "gone" answers count; timeouts, Cloudflare/403, 5xx and network errors never do. */
        fun isNotFound(e: Throwable, hadChapters: Boolean): Boolean = when (e) {
            is HttpException -> e.code == 404 || e.code == 410
            is NoChaptersException, is NoEpisodesException -> hadChapters
            else -> false
        }
    }
}
