package tachiyomi.domain.easteregg

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConsumedStoryTest {

    private val anime = ConsumedStory("Frieren", "Sousou no Frieren", "MANGA")
    private val manga = ConsumedStory("Sousou no Frieren", "Frieren", "TV")
    private val other = ConsumedStory("Berserk", "Berserk", "TV")

    @Test
    fun `link from the anime side unlocks`() {
        assertTrue(hasStoryInBothForms(listOf(anime), listOf(manga.copy(linkedTitle = "x", linkedFormat = null))))
    }

    @Test
    fun `link from the manga side unlocks`() {
        assertTrue(hasStoryInBothForms(listOf(anime.copy(linkedTitle = "x")), listOf(manga)))
    }

    @Test
    fun `different stories or one form only do not unlock`() {
        assertFalse(hasStoryInBothForms(listOf(anime), listOf(other)))
        assertFalse(hasStoryInBothForms(listOf(anime), emptyList()))
        assertFalse(hasStoryInBothForms(emptyList(), listOf(manga)))
    }

    @Test
    fun `an anime sequel link is not a manga link`() {
        val sequel = anime.copy(linkedFormat = "TV")
        assertFalse(hasStoryInBothForms(listOf(sequel), listOf(manga.copy(linkedTitle = "x"))))
    }
}
