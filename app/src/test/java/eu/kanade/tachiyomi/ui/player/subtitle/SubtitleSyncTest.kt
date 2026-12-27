package eu.kanade.tachiyomi.ui.player.subtitle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SubtitleSyncTest {

    // Uneven gaps, so only one shift can line everything up
    private val lines = (0 until 40).map { i ->
        val start = 5_000L + i * 4_000L + (i * i * 137L) % 2_500L
        start..(start + 1_200L + (i * 311L) % 900L)
    }

    private fun shifted(by: Long) = lines.map { (it.first + by)..(it.last + by) }

    @Test
    fun `reads SRT, VTT and ASS times`() {
        assertEquals(listOf(62_500L..63_000L), SubtitleSync.parse("1\n00:01:02,500 --> 00:01:03,000\nHi"))
        assertEquals(listOf(62_500L..63_000L), SubtitleSync.parse("WEBVTT\n\n01:02.500 --> 01:03.000\nHi"))
        assertEquals(listOf(62_500L..63_000L), SubtitleSync.parse("Dialogue: 0,0:01:02.50,0:01:03.00,Default,,Hi"))
    }

    @Test
    fun `finds how far a late subtitle must move earlier`() {
        assertEquals(-7_300, SubtitleSync.delayMs(shifted(7_300), lines))
    }

    @Test
    fun `finds how far an early subtitle must move later`() {
        assertEquals(4_000, SubtitleSync.delayMs(shifted(-4_000), lines))
    }

    @Test
    fun `refuses to guess with too few lines`() {
        assertNull(SubtitleSync.delayMs(lines.take(3), lines))
    }
}
