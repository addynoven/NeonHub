package eu.kanade.domain.track

import eu.kanade.domain.track.manga.interactor.MangaDexTrackerLinks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TrackerProgressTest {

    private fun marked(numbers: List<Double>, progress: Double) =
        itemsBehindTracker(numbers, progress, number = { it }, done = { false })

    @Test
    fun `marks up to the tracker progress and stops when the numbering restarts`() {
        assertEquals(listOf(1.0, 2.0), marked(listOf(1.0, 2.0, 3.0), 2.0))
        assertEquals(listOf(1.0, 2.0), marked(listOf(1.0, 2.0, 1.0, 2.0), 5.0))
    }

    @Test
    fun `marks nothing for a title that is only planned`() {
        assertEquals(emptyList<Double>(), marked(listOf(0.0, 1.0), 0.0))
    }

    @Test
    fun `reads the tracker ids MangaDex links`() {
        val body = """{"data":{"attributes":{"links":{"al":"30002","mal":"2"}}}}"""

        assertEquals(30002L, MangaDexTrackerLinks.trackerId(body, MangaDexTrackerLinks.ANILIST))
        assertNull(MangaDexTrackerLinks.trackerId(body, "kt"))
        assertEquals(
            "https://api.mangadex.org/manga/801513ba-a712-498c-8f57-cae55b38cc92",
            MangaDexTrackerLinks.apiUrl("/manga/801513ba-a712-498c-8f57-cae55b38cc92"),
        )
    }
}
