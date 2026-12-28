package neonhub.screentest.downloads

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.download.library.catalog.DownloadedTitlesGrid
import eu.kanade.tachiyomi.ui.download.library.model.DownloadCatalog
import eu.kanade.tachiyomi.ui.download.library.model.DownloadVolume
import eu.kanade.tachiyomi.ui.download.library.model.DownloadedTitle
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test

class DownloadedTitlesScreenTest : ScreenTest() {

    private val catalog = DownloadCatalog(
        titles = (1L..4L).map {
            DownloadedTitle(
                id = it,
                title = Invented.titles[it.toInt() - 1],
                sourceId = Invented.MANGA_SOURCE,
                sourceName = Invented.SOURCE_NAME,
                inLibrary = it != 4L,
                cover = "fake://downloaded/$it",
                count = it.toInt() * 3,
                bytes = it * 120_000_000L,
            )
        },
        volume = DownloadVolume("/storage/emulated/0", 40_000_000_000L, 128_000_000_000L),
        measuring = false,
    )

    private fun showGrid(anime: Boolean, selected: Set<Long> = emptySet()) {
        show {
            DownloadedTitlesGrid(
                catalog = catalog,
                gridState = rememberLazyGridState(),
                anime = anime,
                search = "",
                onResetSearch = {},
                onOpenQueue = {},
                onTitle = {},
                selected = selected,
                onToggle = {},
                onCatalog = { _, _ -> },
                carousel = null,
                mediaTabs = {},
            )
        }
    }

    @Test
    fun `downloaded manga`() {
        showGrid(anime = false)

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("downloads/titles-manga")
    }

    @Test
    fun `downloaded anime with two selected`() {
        showGrid(anime = true, selected = setOf(1, 2))

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("downloads/titles-anime-selection")
    }
}
