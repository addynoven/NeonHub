package eu.kanade.presentation.entries.components

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PanoramaCoverFlowTest {

    @Test
    fun `only covers at least four by three wide are panoramas`() {
        assertTrue(isPanoramaCover(width = 1600, height = 900))
        assertTrue(isPanoramaCover(width = 400, height = 300))
        assertFalse(isPanoramaCover(width = 300, height = 300))
        assertFalse(isPanoramaCover(width = 200, height = 300))
        assertFalse(isPanoramaCover(width = 0, height = 0))
    }

    @Test
    fun `a wide cover widens its card only when the setting is on`() {
        val on = PanoramaCoverFlowState(enabled = true).apply { onCoverLoaded(1600, 900) }
        val off = PanoramaCoverFlowState(enabled = false).apply { onCoverLoaded(1600, 900) }

        assertEquals(205.dp, on.cardWidth(96.dp))
        assertEquals(ItemCover.Panorama, on.cover)
        assertEquals(96.dp, off.cardWidth(96.dp))
        assertEquals(ItemCover.Book, off.cover)
    }
}
