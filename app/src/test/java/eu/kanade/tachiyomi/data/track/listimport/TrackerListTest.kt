package eu.kanade.tachiyomi.data.track.listimport

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrackerListTest {

    @Test
    fun `AniList lists are read once per title`() {
        val entry = """{"id":9,"status":"CURRENT","progress":4,"score":80,
            "media":{"id":1,"chapters":12,"siteUrl":"u","title":{"english":"One","romaji":"Ichi","native":null}}}"""
        val body = """{"data":{"MediaListCollection":{"lists":[{"entries":[$entry]},{"entries":[$entry]}]}}}"""
        val list = TrackerListParsers.aniList(body)
        assertEquals(1, list.size)
        assertEquals(listOf("One", "Ichi"), list[0].titles)
        assertEquals(ListStatus.CURRENT, list[0].status)
        assertEquals(4.0, list[0].progress)
    }

    @Test
    fun `MyAnimeList anime page keeps progress and next page`() {
        val body = """{"data":[{"node":{"id":2,"title":"Two","num_episodes":24},
            "list_status":{"status":"watching","num_episodes_watched":5,"score":7}}],"paging":{"next":"n"}}"""
        val page = TrackerListParsers.myAnimeList(body, anime = true)
        assertEquals(5.0, page.entries[0].progress)
        assertEquals(24L, page.entries[0].total)
        assertEquals("n", page.next)
    }

    @Test
    fun `a sequel is not ticked for the first series`() {
        assertTrue(TitleMatch.score(listOf("Mob Psycho 100"), "Mob Psycho 100 (Dub)") >= TitleMatch.CONFIDENT)
        assertTrue(TitleMatch.score(listOf("Mob Psycho 100 II"), "Mob Psycho 100") < TitleMatch.CONFIDENT)
        assertTrue(TitleMatch.score(listOf("Overlord"), "Overlord 3") < TitleMatch.CONFIDENT)
    }
}
