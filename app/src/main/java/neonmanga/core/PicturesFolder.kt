package neonmanga.core

import android.content.Context
import android.os.Environment
import eu.kanade.tachiyomi.R
import java.io.File

/** The app's own folder for saved pages, covers and screenshots, inside the phone's Pictures and Documents. */
fun picturesFolderName(context: Context): String = folderName(
    roots = listOf(Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_DOCUMENTS)
        .map(Environment::getExternalStoragePublicDirectory),
    old = context.getString(R.string.old_app_name),
    new = context.getString(R.string.app_name),
)

/** [old] when a folder of that name is already in one of [roots], so saved files stay together; else [new]. */
fun folderName(roots: List<File>, old: String, new: String): String =
    if (roots.any { File(it, old).isDirectory }) old else new
