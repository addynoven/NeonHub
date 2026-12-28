package eu.kanade.tachiyomi.source.novel

import android.content.Context
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.UnmeteredSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import mihon.core.archive.EpubReader
import mihon.core.archive.epubReader
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.storage.service.StorageManager

/**
 * The user's own EPUB and TXT books, read from the `localnovels` folder of the app's storage. A book is a
 * file there, or a folder holding the files of one series.
 */
class LocalNovelSource(
    private val context: Context,
    private val storageManager: StorageManager,
    private val showHiddenFolders: () -> Boolean = { false },
) : CatalogueSource, NovelSource, UnmeteredSource {

    override val id: Long = ID
    override val name: String = "Local novels"
    override val lang: String = "other"
    override val supportsLatest: Boolean = true

    override fun toString() = name

    override fun getFilterList() = FilterList()

    override suspend fun getPopularManga(page: Int) = getSearchManga(page, "", FilterList())

    override suspend fun getLatestUpdates(page: Int): MangasPage = withIOContext {
        list(entries().sortedByDescending { it.lastModified() })
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage = withIOContext {
        val matching = entries()
            .filter { it.name.orEmpty().contains(query, ignoreCase = true) }
            .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
        list(matching)
    }

    override suspend fun getMangaDetails(manga: SManga): SManga = manga

    override suspend fun getChapterList(manga: SManga): List<SChapter> = withIOContext {
        val entry = find(manga.url) ?: return@withIOContext emptyList()
        val files = if (entry.isDirectory) {
            entry.listFiles().orEmpty()
                .filter { it.isBook() }
                .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
        } else {
            listOf(entry)
        }

        files.flatMap { file -> chaptersOf(manga.url, file) }
            .onEachIndexed { index, chapter -> chapter.chapter_number = index + 1f }
            // Newest first, the order sources list chapters in.
            .asReversed()
    }

    override suspend fun getChapterText(chapter: SChapter): String = withIOContext {
        val parts = chapter.url.split(SEPARATOR)
        val entry = find(parts[0]) ?: error("The book is no longer in the folder")
        val file = if (entry.isDirectory) entry.findFile(parts[1]) ?: error("The file is gone") else entry
        if (file.isEpub()) {
            file.epubReader(context).use { it.read(parts[2]) }
        } else {
            LocalBookText.txtToHtml(file.openInputStream().bufferedReader().use { it.readText() })
        }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> = throw UnsupportedOperationException("Unused")

    private fun entries(): List<UniFile> = storageManager.getLocalNovelSourceDirectory()?.listFiles().orEmpty()
        .filter {
            // KMK -->
            val hidden = it.name.orEmpty().startsWith('.')
            (!hidden || (it.isDirectory && showHiddenFolders())) && (it.isDirectory || it.isBook())
            // KMK <--
        }

    private fun find(name: String): UniFile? = storageManager.getLocalNovelSourceDirectory()?.findFile(name)

    private fun list(entries: List<UniFile>): MangasPage {
        val books = entries.map { entry ->
            SManga.create().apply {
                url = entry.name.orEmpty()
                title = if (entry.isDirectory) entry.name.orEmpty() else entry.nameWithoutExtension.orEmpty()
                thumbnail_url = entry.takeIf { it.isDirectory }?.findFile("cover.jpg")?.uri?.toString()
            }
        }
        return MangasPage(books, false)
    }

    private fun chaptersOf(entryName: String, file: UniFile): List<SChapter> {
        val fileName = file.name.orEmpty()
        val bookName = file.nameWithoutExtension.orEmpty()
        fun chapter(title: String, href: String) = SChapter.create().apply {
            url = listOf(entryName, fileName, href).joinToString(SEPARATOR)
            name = title
            date_upload = file.lastModified()
        }
        if (!file.isEpub()) return listOf(chapter(bookName, ""))

        return file.epubReader(context).use { epub ->
            val opfPath = epub.getPackageHref()
            LocalBookText.spinePaths(epub.read(opfPath), opfPath)
                .mapIndexedNotNull { index, path ->
                    LocalBookText.documentTitle(epub.read(path), "$bookName ${index + 1}")?.let { chapter(it, path) }
                }
        }
    }

    private fun EpubReader.read(path: String): String =
        getInputStream(path)?.bufferedReader()?.use { it.readText() }.orEmpty()

    private fun UniFile.isEpub() = extension.equals("epub", ignoreCase = true)

    private fun UniFile.isBook() = isFile && (isEpub() || extension.equals("txt", ignoreCase = true))

    companion object {
        /** In the novel id range, above every plugin id, so it is listed with the novels. */
        val ID: Long = LnReaderNovelSource.sourceIdFor("") or (1L shl 32)

        private const val SEPARATOR = "|"
    }
}
