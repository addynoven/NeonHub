package eu.kanade.domain.source.category

import eu.kanade.domain.source.service.SourcePreferences
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.anime.model.Pin
import tachiyomi.domain.source.anime.model.Pins
import tachiyomi.domain.source.manga.model.Source
import tachiyomi.domain.source.manga.model.Pin as MangaPin

class SourceCategoriesTest {

    // The in-memory store never emits its changes, which is what these tests read
    private class StringSetPreference(private val state: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet())) :
        Preference<Set<String>> by InMemoryPreferenceStore.InMemoryPreference("test", null, emptySet()) {
        override fun get() = state.value
        override fun set(value: Set<String>) {
            state.value = value
        }
        override fun changes() = state
    }

    private val categories = SourceCategories(
        mockk<SourcePreferences> {
            every { sourceCategories } returns StringSetPreference()
            every { animeSourcesInCategories } returns StringSetPreference()
            every { mangaSourcesInCategories } returns StringSetPreference()
        },
    )

    @Test
    fun `anime and manga sources with the same id are kept apart`() = runTest {
        categories.create("Best")
        categories.assignAnimeSource(0, setOf("Best"))

        categories.ofAnimeSources().first() shouldBe mapOf(0L to setOf("Best"))
        categories.ofMangaSources().first() shouldBe emptyMap()
    }

    @Test
    fun `renaming keeps the sources and deleting only drops that category`() = runTest {
        categories.create("Best")
        categories.create("A|B")
        categories.assignAnimeSource(1, setOf("Best", "A|B"))
        categories.assignMangaSource(2, setOf("Best"))

        categories.rename("Best", "Top")
        categories.names().first() shouldBe listOf("A|B", "Top")
        categories.ofAnimeSources().first() shouldBe mapOf(1L to setOf("Top", "A|B"))
        categories.ofMangaSources().first() shouldBe mapOf(2L to setOf("Top"))

        categories.delete("Top")
        categories.ofAnimeSources().first() shouldBe mapOf(1L to setOf("A|B"))
        categories.ofMangaSources().first() shouldBe emptyMap()
    }

    @Test
    fun `a source moves to its categories but stays pinned and last used`() {
        val plain = source(1)
        val grouped = source(2)
        val pinned = source(3).copy(pin = Pins.pinned)
        val lastUsed = source(2).copy(isUsedLast = true)

        val shown = listOf(plain, grouped, pinned, lastUsed)
            .inCategories(mapOf(2L to setOf("Best"), 3L to setOf("Best")))

        shown.map { it.key() } shouldBe listOf("1", "2-Best", "3", "3-Best", "2-lastused")
        // Only the copy at the top may be listed as pinned
        shown.filter { Pin.Actual in it.pin }.map { it.key() } shouldBe listOf("3")
    }

    @Test
    fun `an unpinned manga source is listed in its category, not as pinned`() {
        val source = Source(id = 1, lang = "en", name = "Source", supportsLatest = true, isStub = false)

        val shown = listOf(source).inCategories(mapOf(1L to setOf("Best"))).single()

        shown.category shouldBe "Best"
        (MangaPin.Actual in shown.pin) shouldBe false
    }

    private fun source(id: Long) =
        AnimeSource(id = id, lang = "en", name = "Source $id", supportsLatest = true, isStub = false)

    @Test
    fun `without the filter a categorised source also stays under its language`() {
        val source = Source(id = 1, lang = "en", name = "One", supportsLatest = true, isStub = false)

        listOf(source).inCategories(mapOf(1L to setOf("Best")), hideFromLanguage = false)
            .map { it.category } shouldBe listOf(null, "Best")
    }
}
