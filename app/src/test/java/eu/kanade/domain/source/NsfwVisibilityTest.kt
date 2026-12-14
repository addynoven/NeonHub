package eu.kanade.domain.source

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NsfwVisibilityTest {

    @Test
    fun `everything is visible when not hiding NSFW`() {
        assertEquals(true, isNsfwVisible(isNsfw = true, hideNsfw = false, nsfwOnly = false))
        assertEquals(true, isNsfwVisible(isNsfw = false, hideNsfw = false, nsfwOnly = false))
    }

    @Test
    fun `hiding NSFW removes only NSFW entries`() {
        assertEquals(false, isNsfwVisible(isNsfw = true, hideNsfw = true, nsfwOnly = false))
        assertEquals(true, isNsfwVisible(isNsfw = false, hideNsfw = true, nsfwOnly = false))
    }

    @Test
    fun `NSFW only keeps just NSFW entries`() {
        assertEquals(true, isNsfwVisible(isNsfw = true, hideNsfw = false, nsfwOnly = true))
        assertEquals(false, isNsfwVisible(isNsfw = false, hideNsfw = false, nsfwOnly = true))
    }

    @Test
    fun `hiding NSFW wins over NSFW only`() {
        assertEquals(false, isNsfwVisible(isNsfw = true, hideNsfw = true, nsfwOnly = true))
        assertEquals(false, isNsfwVisible(isNsfw = false, hideNsfw = true, nsfwOnly = true))
    }
}
