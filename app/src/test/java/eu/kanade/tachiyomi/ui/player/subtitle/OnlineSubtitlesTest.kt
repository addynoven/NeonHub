package eu.kanade.tachiyomi.ui.player.subtitle

import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class OnlineSubtitlesTest {

    @Test
    fun `title loses season and dub tags`() {
        assertEquals("Attack on Titan", OnlineSubtitles.cleanTitle("Attack on Titan Season 3 Part 2 (Dub)"))
        assertEquals(3, OnlineSubtitles.seasonOf("Attack on Titan Season 3 Part 2"))
        assertEquals(2, OnlineSubtitles.seasonOf("Mob Psycho 100 2nd Season"))
        assertEquals(1, OnlineSubtitles.seasonOf("Mob Psycho 100"))
    }

    @Test
    fun `language tags become three letter codes`() {
        assertEquals("eng", OnlineSubtitles.languageCode("en-US"))
        assertEquals("eng", OnlineSubtitles.languageCode("eng"))
    }

    @Test
    fun `wanted language comes first, then the closest release`() {
        val body = """{"subtitles":[
            {"id":"1","url":"u","lang":"fre","subtitleFileName":"Show.S01E01.1080p.WEB-DL.srt"},
            {"id":"2","url":"u","lang":"eng","subtitleFileName":"Show.S01E01.DVDRip.srt"},
            {"id":"3","url":"u","lang":"eng","subtitleFileName":"Show.S01E01.1080p.WEB-DL.srt","extra":1}
        ]}"""
        val ranked = OnlineSubtitles.rank(
            OnlineSubtitles(OkHttpClient()).parse(body),
            "Show.S01E01.1080p.WEB-DL",
            listOf("en"),
        )
        assertEquals(listOf("3", "2", "1"), ranked.map { it.id })
    }
}
