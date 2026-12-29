package eu.kanade.domain.track.auto

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import kotlin.time.Duration.Companion.days

enum class AutoTrackType { MANGA, ANIME }

/** A manga, novel or anime entry, as stored by auto-tracking. */
@Serializable
data class AutoTrackEntry(val type: AutoTrackType, val id: Long) {
    val key: String get() = "${type.name}:$id"

    companion object {
        fun fromKey(key: String): AutoTrackEntry? {
            val type = AutoTrackType.entries.find { it.name == key.substringBefore(':') } ?: return null
            return AutoTrackEntry(type, key.substringAfter(':').toLongOrNull() ?: return null)
        }
    }
}

/** A tracker title auto-tracking was not sure enough about to link on its own. */
@Serializable
data class AutoTrackSuggestion(
    val entry: AutoTrackEntry,
    val trackerId: Long,
    val remoteId: Long,
    val title: String,
    val trackingUrl: String,
    val total: Long,
    /** An adult entry on a tracker without private entries: linking shows it on the user's public list. */
    val public: Boolean,
)

/**
 * What auto-tracking still has to do, has asked, and must leave alone. Entry ids only mean something on
 * this install, so none of it goes into backups.
 */
@Inject
@SingleIn(AppScope::class)
class AutoTrackStore(preferenceStore: PreferenceStore) {

    private val pending = preferenceStore.getStringSet(Preference.appStateKey("auto_track_pending"))

    /** Entries auto-tracking is finished with: linked, asked and declined, or untracked by the user. */
    private val settled = preferenceStore.getStringSet(Preference.appStateKey("auto_track_finished"))

    /** What earlier builds settled, also when nothing was found or the search failed. Only read. */
    private val settledBefore = preferenceStore.getStringSet(Preference.appStateKey("auto_track_settled"))

    /** When the trackers last had nothing to link, as "entry@milliseconds". */
    private val tried = preferenceStore.getStringSet(Preference.appStateKey("auto_track_tried"))

    private val expiredLogins = preferenceStore.getStringSet(Preference.appStateKey("auto_track_expired_logins"))

    private val suggestions = preferenceStore.getStringSet(Preference.appStateKey("auto_track_suggestions"))

    fun pendingEntries(): List<AutoTrackEntry> = pending.get().mapNotNull(AutoTrackEntry::fromKey)

    fun isSettled(entry: AutoTrackEntry) = entry.key in settled.get()

    fun wasSettledByAnEarlierBuild(entry: AutoTrackEntry) = entry.key in settledBefore.get()

    fun triedRecently(entry: AutoTrackEntry, now: Long) =
        tried.get().any { it.substringBefore('@') == entry.key && isRecent(it, now) }

    /** Nothing to link for now: ask again the next time [entry] is read or watched, a day from [now] at the earliest. */
    @Synchronized
    fun retryLater(entry: AutoTrackEntry, now: Long) {
        val others = tried.get().filter { it.substringBefore('@') != entry.key && isRecent(it, now) }
        tried.set(others.toSet() + "${entry.key}@$now")
        removePending(entry)
    }

    /** Whether the user still has to be told that the login of [trackerId] has expired. */
    @Synchronized
    fun reportExpiredLogin(trackerId: Long): Boolean {
        val first = trackerId.toString() !in expiredLogins.get()
        if (first) expiredLogins.set(expiredLogins.get() + trackerId.toString())
        return first
    }

    @Synchronized
    fun loginWorks(trackerId: Long) {
        if (trackerId.toString() in expiredLogins.get()) expiredLogins.set(expiredLogins.get() - trackerId.toString())
    }

    private fun isRecent(record: String, now: Long) =
        now - (record.substringAfter('@').toLongOrNull() ?: 0L) in 0 until RETRY_AFTER

    @Synchronized
    fun addPending(entry: AutoTrackEntry) = pending.set(pending.get() + entry.key)

    @Synchronized
    fun removePending(entry: AutoTrackEntry) = pending.set(pending.get() - entry.key)

    @Synchronized
    fun clearPending() = pending.delete()

    /** Never auto-track [entry] again. */
    @Synchronized
    fun settle(entry: AutoTrackEntry) {
        settled.set(settled.get() + entry.key)
        removePending(entry)
    }

    /** The user untracked [entry] or said no: drop whatever was waiting for it too. */
    @Synchronized
    fun block(entry: AutoTrackEntry) {
        settle(entry)
        removeSuggestion(entry)
    }

    /** One question per entry: the first one stays. */
    @Synchronized
    fun suggest(suggestion: AutoTrackSuggestion) {
        if (decode(suggestions.get()).any { it.entry == suggestion.entry }) return
        suggestions.set(suggestions.get() + Json.encodeToString(suggestion))
    }

    @Synchronized
    fun removeSuggestion(entry: AutoTrackEntry) {
        suggestions.set(suggestions.get().filterTo(HashSet()) { decode(setOf(it)).none { s -> s.entry == entry } })
    }

    fun suggestionFor(entry: AutoTrackEntry): Flow<AutoTrackSuggestion?> = suggestions.changes()
        .map { stored -> decode(stored).find { it.entry == entry } }
        .distinctUntilChanged()

    private fun decode(stored: Set<String>) = stored.mapNotNull {
        runCatching { Json.decodeFromString<AutoTrackSuggestion>(it) }.getOrNull()
    }

    private companion object {
        val RETRY_AFTER = 1.days.inWholeMilliseconds
    }
}
