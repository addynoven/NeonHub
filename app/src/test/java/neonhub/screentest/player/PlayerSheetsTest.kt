package neonhub.screentest.player

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import dev.vivvvek.seeker.Segment
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.ui.player.PlayerViewModel.VideoTrack
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.AudioTracksSheet
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.ChaptersSheet
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.HosterState
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.QualitySheet
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.ScreenshotSheet
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.SubtitlesSheet
import kotlinx.collections.immutable.persistentListOf
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.MR

/** The player's sheets. The video behind them only plays on a phone. */
class PlayerSheetsTest : ScreenTest() {

    private fun sheet(name: String, shown: String) {
        compose.onNodeWithText(shown, substring = true).assertIsDisplayed()
        snapshot("player/$name", wholeScreen = true)
    }

    @Test
    fun `audio tracks`() {
        show {
            AudioTracksSheet(
                tracks = persistentListOf(VideoTrack(1, "Original", "ja"), VideoTrack(2, "Dub", "en")),
                selectedId = 1,
                onSelect = {},
                onAddAudioTrack = {},
                onOpenDelayPanel = {},
                onDismissRequest = {},
            )
        }

        sheet("audio", "Original")
    }

    @Test
    fun `subtitle tracks`() {
        show {
            SubtitlesSheet(
                tracks = persistentListOf(VideoTrack(1, "Full", "en"), VideoTrack(2, "Signs only", "en")),
                selectedTracks = persistentListOf(1, -1),
                onSelect = {},
                onAddSubtitle = {},
                onGetSubtitles = {},
                onSearchSubtitles = {},
                onOpenSubtitleSettings = {},
                onOpenSubtitleDelay = {},
                onDismissRequest = {},
            )
        }

        sheet("subtitles", "Signs only")
    }

    @Test
    fun `video chapters`() {
        val chapters = persistentListOf(Segment("Opening", 0f), Segment("The story", 90f), Segment("Ending", 1300f))
        show {
            ChaptersSheet(
                chapters = chapters,
                currentChapter = chapters[1],
                onClick = {},
                onDismissRequest = {},
                dismissSheet = false,
            )
        }

        sheet("chapters", "The story")
    }

    @Test
    fun `quality choice`() {
        val videos = listOf(Video(videoTitle = "1080p Sub"), Video(videoTitle = "720p Sub"))
        show {
            QualitySheet(
                isLoadingHosters = false,
                hosterState = listOf(
                    HosterState.Ready("Harbor", videos, videos.map { Video.State.READY }),
                    HosterState.Error("Lighthouse"),
                ),
                expandedState = listOf(true, false),
                selectedVideoIndex = 0 to 0,
                onClickHoster = {},
                onReloadHoster = {},
                onClickVideo = { _, _ -> },
                onDownloadVideo = { _, _ -> },
                onCheckVideo = { _, _ -> },
                videoDownload = null,
                onCancelDownload = {},
                onReload = {},
                onEditPriority = {},
                displayHosters = true to true,
                onDismissRequest = {},
                dismissSheet = false,
            )
        }

        sheet("quality", "1080p Sub")
    }

    @Test
    fun `screenshot choices`() {
        show {
            ScreenshotSheet(
                isLocalSource = false,
                hasSubTracks = true,
                showSubtitles = true,
                onToggleShowSubtitles = {},
                cachePath = "",
                onSetAsArt = { _, _ -> },
                onShare = {},
                onSave = {},
                takeScreenshot = { _, _ -> null },
                onDismissRequest = {},
            )
        }

        sheet("screenshot", string(MR.strings.action_share))
    }
}
