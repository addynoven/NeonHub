package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.tachiyomi.animesource.model.Video
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MobileQualityCapTest {

    private fun video(title: String, preferred: Boolean = false) = Video(videoTitle = title, preferred = preferred)

    private fun titles(videos: List<Video>) = videos.map { it.videoTitle }

    @Test
    fun `no cap keeps the order`() {
        val videos = listOf(video("1080p"), video("360p"))
        assertEquals(videos, MobileQualityCap.sort(videos, 0))
    }

    @Test
    fun `videos over the cap go last and lose the preferred mark`() {
        val videos = listOf(video("1080p", preferred = true), video("720p"), video("Auto"), video("360p"))
        val sorted = MobileQualityCap.sort(videos, 720)
        assertEquals(listOf("720p", "Auto", "360p", "1080p"), titles(sorted))
        assertEquals(false, sorted.last().preferred)
    }

    @Test
    fun `the smallest video comes first when none fit`() {
        val videos = listOf(video("1080p"), video("720p"))
        assertEquals(listOf("720p", "1080p"), titles(MobileQualityCap.sort(videos, 480)))
    }
}
