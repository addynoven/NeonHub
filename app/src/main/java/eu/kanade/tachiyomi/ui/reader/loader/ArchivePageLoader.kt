package eu.kanade.tachiyomi.ui.reader.loader

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import mihon.core.archive.ArchiveReader
import tachiyomi.core.common.util.system.ImageUtil
import java.io.File
import java.util.Locale

/**
 * Loader used to load a chapter from an archive file.
 */
internal class ArchivePageLoader(
    private val reader: ArchiveReader,
    // SY -->
    private val mode: Int = ReaderPreferences.ArchiveReaderMode.LOAD_FROM_FILE,
    private val cacheDir: File? = null,
    // SY <--
) : PageLoader() {
    override var isLocal: Boolean = true

    // SY -->
    private val tmpDir = cacheDir
        ?.takeIf { mode == ReaderPreferences.ArchiveReaderMode.CACHE_TO_DISK }
        ?.let { File(it, "reader_archive_${System.identityHashCode(this)}") }
    // SY <--

    // SY -->
    override suspend fun getPages(): List<ReaderPage> =
        if (tmpDir != null) extractToDisk(tmpDir) else readPages()

    private suspend fun extractToDisk(dir: File): List<ReaderPage> {
        dir.deleteRecursively()
        dir.mkdirs()
        reader.useEntries { entries ->
            entries
                .filter { it.isFile && ImageUtil.isImage(it.name) { reader.getInputStream(it.name)!! } }
                .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
                .forEachIndexed { i, entry ->
                    // Numbered, so names that repeat between folders in the archive don't overwrite each other
                    File(dir, "%06d.%s".format(Locale.ROOT, i, entry.name.substringAfterLast('.')))
                        .outputStream()
                        .use { output -> reader.getInputStream(entry.name)!!.use { it.copyTo(output) } }
                }
        }
        return DirectoryPageLoader(UniFile.fromFile(dir)!!).getPages()
    }
    // SY <--

    private fun readPages(): List<ReaderPage> = reader.useEntries { entries ->
        entries
            .filter { it.isFile && ImageUtil.isImage(it.name) { reader.getInputStream(it.name)!! } }
            .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
            .mapIndexed { i, entry ->
                // SY -->
                val bytes = if (mode == ReaderPreferences.ArchiveReaderMode.LOAD_INTO_MEMORY) {
                    reader.getInputStream(entry.name)!!.use { it.readBytes() }
                } else {
                    null
                }
                // SY <--
                ReaderPage(i).apply {
                    stream = { bytes?.inputStream() ?: reader.getInputStream(entry.name)!! }
                    status = Page.State.READY
                }
            }
            .toList()
    }

    override suspend fun loadPage(page: ReaderPage) {
        check(!isRecycled)
    }

    override fun recycle() {
        super.recycle()
        reader.close()
        // SY -->
        tmpDir?.deleteRecursively()
        // SY <--
    }
}
