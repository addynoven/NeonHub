package eu.kanade.tachiyomi.source.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LocalBookTextTest {

    @Test
    fun `txt splits on blank lines and joins wrapped lines`() {
        assertEquals("<p>one two</p><p>a &lt; b</p>", LocalBookText.txtToHtml("one\r\ntwo\r\n\r\na < b\n"))
    }

    @Test
    fun `txt without blank lines splits on each line`() {
        assertEquals("<p>one</p><p>two</p>", LocalBookText.txtToHtml("one\ntwo"))
    }

    @Test
    fun `spine paths follow the reading order and resolve from the package folder`() {
        val opf = """
            <package><manifest>
            <item id="b" href="text/b%20c.xhtml" media-type="application/xhtml+xml"/>
            <item id="a" href="../a.xhtml" media-type="application/xhtml+xml"/>
            </manifest><spine><itemref idref="a"/><itemref idref="b"/></spine></package>
        """
        assertEquals(listOf("a.xhtml", "OEBPS/text/b c.xhtml"), LocalBookText.spinePaths(opf, "OEBPS/content.opf"))
    }

    @Test
    fun `a document without text is not a chapter`() {
        assertNull(LocalBookText.documentTitle("<body><img src='c.jpg'/></body>", "x"))
        assertEquals("Down", LocalBookText.documentTitle("<body><h2>Down</h2><p>t</p></body>", "x"))
    }
}
