package eu.kanade.tachiyomi.data.filler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FillerTagsTest {

    private fun row(number: Int, badge: String?) = """
        <tr class="episode-list-data">
          <td class="episode-number nowrap" data-raw="$number">$number</td>
          <td class="episode-title">Title
            ${badge?.let { """<span class="icon-episode-type-bg">$it</span>""" }.orEmpty()}
          </td>
        </tr>
    """

    @Test
    fun `keeps only filler episodes`() {
        val page = FillerTags.parse("<table>${row(1, null)}${row(2, "Filler")}${row(3, "Recap")}</table>")

        assertEquals(3, page.rows)
        assertEquals(setOf(2.0), page.filler)
    }

    @Test
    fun `a page without episodes is empty`() {
        assertEquals(FillerTags.Page(0, emptySet()), FillerTags.parse("<html></html>"))
    }
}
