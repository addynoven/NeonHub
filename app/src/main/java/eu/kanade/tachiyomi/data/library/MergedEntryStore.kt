package eu.kanade.tachiyomi.data.library

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Persists merged entry relationships (primary entry ID -> list of secondary entry IDs)
 * so chapters/episodes from multiple sources appear in one unified list.
 */
object MergedEntryStore {
    private const val FILE_NAME = "merged_entries.json"
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val _merges = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    private var loaded = false

    fun mergesFlow(context: Context): StateFlow<Map<String, List<Long>>> {
        ensureLoaded(context)
        return _merges.asStateFlow()
    }

    /** Every merge, by [key]. */
    fun all(context: Context): Map<String, List<Long>> {
        ensureLoaded(context)
        return _merges.value
    }

    // KMK --> how duplicates are removed, per primary entry
    private const val MODES_FILE_NAME = "merged_entries_dedupe.json"
    private val _modes = MutableStateFlow<Map<String, Int>>(emptyMap())
    val modes: StateFlow<Map<String, Int>> = _modes.asStateFlow()

    /** Needs the store to be loaded, which reading the merged ids does. */
    fun dedupeMode(isManga: Boolean, primaryId: Long): Int =
        _modes.value[key(isManga, primaryId)] ?: MergedChapters.DEDUPE_PRIORITY

    fun setDedupeMode(context: Context, isManga: Boolean, primaryId: Long, mode: Int) {
        synchronized(lock) {
            ensureLoadedLocked(context)
            _modes.value = _modes.value + (key(isManga, primaryId) to mode)
            runCatching { File(context.filesDir, MODES_FILE_NAME).writeText(json.encodeToString(_modes.value)) }
        }
    }

    /** Moves a merged entry one place up the priority list. */
    fun moveUp(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long) {
        synchronized(lock) {
            ensureLoadedLocked(context)
            val k = key(isManga, primaryId)
            val ids = _merges.value[k].orEmpty().toMutableList()
            val index = ids.indexOf(secondaryId)
            if (index <= 0) return
            ids.add(index - 1, ids.removeAt(index))
            saveLocked(context, _merges.value + (k to ids.toList()))
        }
    }
    // KMK <--

    fun key(isManga: Boolean, primaryId: Long): String = "${if (isManga) "manga" else "anime"}:$primaryId"

    fun getMergedIds(context: Context, isManga: Boolean, primaryId: Long): List<Long> {
        ensureLoaded(context)
        return _merges.value[key(isManga, primaryId)].orEmpty()
    }

    fun addMerge(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long) {
        if (primaryId == secondaryId) return
        synchronized(lock) {
            ensureLoadedLocked(context)
            val k = key(isManga, primaryId)
            val existing = _merges.value[k].orEmpty()
            if (secondaryId in existing) return
            val next = _merges.value.toMutableMap().apply {
                put(k, existing + secondaryId)
            }
            saveLocked(context, next)
        }
    }

    fun removeMerge(context: Context, isManga: Boolean, primaryId: Long, secondaryId: Long) {
        synchronized(lock) {
            ensureLoadedLocked(context)
            val k = key(isManga, primaryId)
            val existing = _merges.value[k].orEmpty()
            val updated = existing.filterNot { it == secondaryId }
            val next = _merges.value.toMutableMap().apply {
                if (updated.isEmpty()) remove(k) else put(k, updated)
            }
            saveLocked(context, next)
        }
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            ensureLoadedLocked(context)
        }
    }

    private fun ensureLoadedLocked(context: Context) {
        if (loaded) return
        val file = File(context.filesDir, FILE_NAME)
        _merges.value = if (file.exists()) {
            runCatching { json.decodeFromString<Map<String, List<Long>>>(file.readText()) }
                .getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        // KMK -->
        _modes.value = runCatching {
            json.decodeFromString<Map<String, Int>>(File(context.filesDir, MODES_FILE_NAME).readText())
        }.getOrDefault(emptyMap())
        // KMK <--
        loaded = true
    }

    private fun saveLocked(context: Context, map: Map<String, List<Long>>) {
        _merges.value = map
        loaded = true
        runCatching {
            File(context.filesDir, FILE_NAME).writeText(json.encodeToString(map))
        }
    }
}
