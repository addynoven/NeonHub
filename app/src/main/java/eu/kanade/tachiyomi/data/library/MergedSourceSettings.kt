package eu.kanade.tachiyomi.data.library

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import java.io.File

// KMK -->
/**
 * The per source switches of a merged entry (Komikku's getChapterUpdates and downloadChapters). Only the
 * switched off ones are stored, so both are on unless the user says otherwise.
 */
object MergedSourceSettings {
    private const val FILE_NAME = "merged_entries_sources.json"
    const val NO_UPDATES = 1
    const val NO_DOWNLOADS = 2

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val _flags = MutableStateFlow<Map<String, Int>>(emptyMap())
    private var loaded = false

    private val _refreshed = MutableStateFlow(0)

    /** Changes when merged sources got new chapters, so the open entry reads them again. */
    val refreshed: StateFlow<Int> = _refreshed.asStateFlow()

    fun notifyRefreshed() = _refreshed.update { it + 1 }

    fun flowOf(context: Context): StateFlow<Map<String, Int>> {
        ensureLoaded(context)
        return _flags.asStateFlow()
    }

    fun key(isManga: Boolean, primaryId: Long, secondaryId: Long): String =
        "${MergedEntryStore.key(isManga, primaryId)}:$secondaryId"

    fun flags(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long): Int {
        ensureLoaded(context)
        return _flags.value[key(isManga, primaryId, secondaryId)] ?: 0
    }

    fun toggle(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long, flag: Int) {
        synchronized(lock) {
            ensureLoaded(context)
            val k = key(isManga, primaryId, secondaryId)
            set(context, k, (_flags.value[k] ?: 0) xor flag)
        }
    }

    fun restore(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long, flags: Int) {
        synchronized(lock) {
            ensureLoaded(context)
            set(context, key(isManga, primaryId, secondaryId), flags)
        }
    }

    private fun set(context: Context, key: String, flags: Int) {
        _flags.value = if (flags == 0) _flags.value - key else _flags.value + (key to flags)
        runCatching { File(context.filesDir, FILE_NAME).writeText(json.encodeToString(_flags.value)) }
    }

    private fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            _flags.value = runCatching {
                json.decodeFromString<Map<String, Int>>(File(context.filesDir, FILE_NAME).readText())
            }.getOrDefault(emptyMap())
            loaded = true
        }
    }
}
// KMK <--
