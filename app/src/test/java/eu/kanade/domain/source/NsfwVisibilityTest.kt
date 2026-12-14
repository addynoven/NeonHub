package eu.kanade.domain.source

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NsfwVisibilityTest {

    @Test
    fun `everything is visible when not hiding NSFW`() {
        assertEquals(true, isNsfwVisible(isNsfw = true, hideNsfw = false))
        assertEquals(true, isNsfwVisible(isNsfw = false, hideNsfw = false))
    }

    @Test
    fun `hiding NSFW removes only NSFW entries`() {
        assertEquals(false, isNsfwVisible(isNsfw = true, hideNsfw = true))
        assertEquals(true, isNsfwVisible(isNsfw = false, hideNsfw = true))
    }
}
