package eu.kanade.domain.source

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NsfwVisibilityTest {

    @Test
    fun `everything is visible by default`() {
        assertEquals(true, isNsfwVisible(isNsfw = true, showNsfw = true, nsfwOnly = false))
        assertEquals(true, isNsfwVisible(isNsfw = false, showNsfw = true, nsfwOnly = false))
    }

    @Test
    fun `hiding NSFW removes only NSFW entries`() {
        assertEquals(false, isNsfwVisible(isNsfw = true, showNsfw = false, nsfwOnly = false))
        assertEquals(true, isNsfwVisible(isNsfw = false, showNsfw = false, nsfwOnly = false))
    }

    @Test
    fun `NSFW only keeps just NSFW entries`() {
        assertEquals(true, isNsfwVisible(isNsfw = true, showNsfw = true, nsfwOnly = true))
        assertEquals(false, isNsfwVisible(isNsfw = false, showNsfw = true, nsfwOnly = true))
    }

    @Test
    fun `hiding NSFW wins over NSFW only`() {
        assertEquals(false, isNsfwVisible(isNsfw = true, showNsfw = false, nsfwOnly = true))
        assertEquals(false, isNsfwVisible(isNsfw = false, showNsfw = false, nsfwOnly = true))
    }
}
