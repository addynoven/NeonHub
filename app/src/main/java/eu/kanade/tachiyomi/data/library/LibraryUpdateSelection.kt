package eu.kanade.tachiyomi.data.library

import android.content.Context
import java.io.File

// KMK -->
/** The entries picked for "Update selected". In a file because WorkManager's input data is limited to 10 KB. */
object LibraryUpdateSelection {

    fun write(context: Context, isManga: Boolean, ids: Collection<Long>) {
        file(context, isManga).writeText(ids.joinToString(","))
    }

    fun read(context: Context, isManga: Boolean): Set<Long> =
        runCatching { parse(file(context, isManga).readText()) }.getOrDefault(emptySet())

    fun parse(text: String): Set<Long> = text.split(',').mapNotNullTo(HashSet()) { it.trim().toLongOrNull() }

    private fun file(context: Context, isManga: Boolean) =
        File(context.filesDir, "library_update_selection_${if (isManga) "manga" else "anime"}")
}
// KMK <--
