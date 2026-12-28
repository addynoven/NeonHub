package eu.kanade.tachiyomi.ui.reader.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NovelChapterLinkTest {

    @Test
    fun `a relative path takes the address the source builds`() {
        assertEquals("https://site.test/c/1", webUrlOf("/c/1") { "https://site.test/c/1" })
    }

    @Test
    fun `a whole address is kept as it is`() {
        assertEquals("https://other.test/c/1", webUrlOf("https://other.test/c/1") { "https://site.testhttps://other" })
    }

    @Test
    fun `no link when the source gives no web address`() {
        assertEquals(null, webUrlOf("/c/1") { "/c/1" })
        assertEquals(null, webUrlOf("/c/1") { error("not supported") })
    }
}
