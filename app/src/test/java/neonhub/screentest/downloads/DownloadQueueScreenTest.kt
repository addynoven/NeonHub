package neonhub.screentest.downloads

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.download.DownloadQueueList
import eu.kanade.tachiyomi.ui.download.DownloadQueueEntry
import eu.kanade.tachiyomi.ui.download.DownloadQueueSection
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test

class DownloadQueueScreenTest : ScreenTest() {

    private val manga = Invented.manga(1)
    private val anime = Invented.anime(2)

    private fun showQueue(section: DownloadQueueSection) {
        show {
            DownloadQueueList(
                sections = listOf(section),
                lazyListState = rememberLazyListState(),
                contentPadding = PaddingValues(),
                onReorder = {},
                onMove = { _, _ -> },
                onMoveSeries = { _, _ -> },
                onCancel = {},
                onCancelSeries = {},
            )
        }
    }

    @Test
    fun `manga queue`() {
        val downloads = (4..6).map { DownloadQueueEntry.Manga(Invented.mangaDownload(manga, it)) }
        showQueue(DownloadQueueSection(Invented.MANGA_SOURCE, Invented.SOURCE_NAME, downloads))

        compose.onNodeWithText("Chapter 4").assertIsDisplayed()
        snapshot("downloads/queue-manga")
    }

    @Test
    fun `anime queue`() {
        val downloads = (4..6).map { DownloadQueueEntry.Anime(Invented.animeDownload(anime, it)) }
        showQueue(DownloadQueueSection(Invented.ANIME_SOURCE, Invented.ANIME_SOURCE_NAME, downloads))

        compose.onNodeWithText("Episode 4", substring = true).assertIsDisplayed()
        snapshot("downloads/queue-anime")
    }
}
