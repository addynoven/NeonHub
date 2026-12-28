package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.hippo.unifile.UniFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import tachiyomi.core.common.util.system.logcat

/**
 * Picks EPUB and TXT files with the system file picker and copies them into the `localnovels` folder, so
 * nobody has to reach that folder by hand. The same way Tsundoku imports books.
 */
@Composable
fun AddBookButton(onAdded: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val folder = context.appGraph.storageManager.getLocalNovelSourceDirectory()
            val added = withContext(Dispatchers.IO) { uris.count { copyBook(context, it, folder) } }
            val skipped = uris.size - added
            val message = when {
                skipped == 0 -> "Added $added"
                added == 0 -> "Nothing added: pick .epub or .txt files you have not added yet"
                else -> "Added $added, skipped $skipped"
            }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            onAdded()
        }
    }

    ExtendedFloatingActionButton(
        // Every type: many file apps do not label EPUB files as such.
        onClick = { picker.launch(arrayOf("*/*")) },
        icon = { Icon(MaterialSymbols.Rounded.Add, contentDescription = null) },
        text = { Text("Add book") },
    )
}

private fun copyBook(context: Context, uri: Uri, folder: UniFile?): Boolean {
    val name = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
        // "|" separates the parts of a chapter address.
        ?.replace('|', '-')
        ?: return false
    val isBook = name.endsWith(".epub", ignoreCase = true) || name.endsWith(".txt", ignoreCase = true)
    if (!isBook || folder == null || folder.findFile(name) != null) return false

    val target = folder.createFile(name) ?: return false
    return try {
        context.contentResolver.openInputStream(uri)!!.use { input ->
            target.openOutputStream().use { input.copyTo(it) }
        }
        true
    } catch (e: Exception) {
        context.logcat(LogPriority.ERROR, e) { "Could not add the book" }
        target.delete()
        false
    }
}
