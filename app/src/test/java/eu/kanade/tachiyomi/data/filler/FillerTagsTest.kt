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

    @Test
    fun `takes the MyAnimeList id of the matching title only`() {
        val response = """{"data":{"Page":{"media":[
            {"idMal":2472,"title":{"romaji":"Naruto Shippuuden Movie"},"synonyms":[]},
            {"idMal":1735,"title":{"romaji":"NARUTO: Shippuuden","english":"Naruto: Shippuden"}}
        ]}}}"""

        assertEquals(1735, FillerTags.matchMalId(response, listOf("Naruto Shippuden")))
        assertEquals(null, FillerTags.matchMalId(response, listOf("Bleach")))
    }
}
