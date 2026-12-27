package eu.kanade.tachiyomi.data.download.manga

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.novel.NovelSource
import java.io.IOException

/*
 * Offline novel chapters: a downloaded chapter is a normal chapter folder holding the chapter's HTML.
 * Approach adapted from Tsundoku (https://github.com/tsundoku-otaku/tsundoku, Apache-2.0).
 */

private const val NOVEL_CHAPTER_FILE = "001.html"

/** Fetches the text of [chapter] and saves it in [dir]. Fails rather than saving an empty chapter. */
internal suspend fun saveNovelChapter(source: NovelSource, chapter: SChapter, dir: UniFile) {
    val html = source.getChapterText(chapter)
    if (html.isBlank()) throw IOException("The source returned no text for this chapter")

    val file = dir.createFile(NOVEL_CHAPTER_FILE) ?: throw IOException("Could not create $NOVEL_CHAPTER_FILE")
    file.openOutputStream().use { it.write(html.toByteArray()) }
}

/** The saved text in a downloaded chapter folder, or null if there is none. */
internal fun readNovelChapterFile(dir: UniFile): String? =
    dir.findFile(NOVEL_CHAPTER_FILE)
        ?.openInputStream()
        ?.use { it.readBytes().decodeToString() }
        ?.takeIf { it.isNotBlank() }
