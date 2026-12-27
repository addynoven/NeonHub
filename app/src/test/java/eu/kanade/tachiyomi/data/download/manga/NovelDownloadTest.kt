package eu.kanade.tachiyomi.data.download.manga

import android.text.TextUtils
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.novel.NovelSource
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

class NovelDownloadTest {

    @TempDir
    lateinit var temp: File

    // UniFile checks names with TextUtils, which plain unit tests don't provide
    @BeforeEach
    fun setUp() {
        mockkStatic(TextUtils::class)
        every { TextUtils.isEmpty(any()) } answers { firstArg<CharSequence?>().isNullOrEmpty() }
    }

    @AfterEach
    fun tearDown() = unmockkStatic(TextUtils::class)

    private fun sourceReturning(html: String) = object : NovelSource {
        override suspend fun getChapterText(chapter: SChapter) = html
    }

    @Test
    fun `saved chapter text can be read back`() = runTest {
        val dir = UniFile.fromFile(temp)!!
        saveNovelChapter(sourceReturning("<p>héllo</p>"), SChapter.create(), dir)
        assertEquals("<p>héllo</p>", readNovelChapterFile(dir))
    }

    @Test
    fun `an empty chapter is not saved`() {
        val dir = UniFile.fromFile(temp)!!
        assertThrows(IOException::class.java) {
            runTest { saveNovelChapter(sourceReturning("  "), SChapter.create(), dir) }
        }
        assertNull(readNovelChapterFile(dir))
    }
}
