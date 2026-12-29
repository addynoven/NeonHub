package eu.kanade.tachiyomi.ui.entries

import eu.kanade.tachiyomi.ui.entries.anime.AnimeViewModel
import eu.kanade.tachiyomi.ui.entries.anime.RelatedAnime
import eu.kanade.tachiyomi.ui.entries.manga.MangaViewModel
import eu.kanade.tachiyomi.ui.entries.manga.RelatedManga
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.related.WatchOrder
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles

/** The Recommendations page lists what all four tiers found, in the order of the tiers. */
class RecommendationsPageTest {

    private val provider = RelatedTitles(
        recommendations = listOf(RelatedMedia("test", "1", "From a provider", kind = RelatedKind.RECOMMENDATION)),
    )

    private fun manga(name: String) = Manga.create().copy(url = "/$name", ogTitle = name)

    private fun anime(name: String) = Anime.create().copy(url = "/$name", ogTitle = name)

    private fun <L> names(items: List<WatchOrder.Item<L>>, title: (L) -> String) = items.map {
        when (it) {
            is WatchOrder.Item.Local -> title(it.entry)
            is WatchOrder.Item.External -> it.media.title
        }
    }

    private fun mangaState(groups: List<RelatedManga>?, fetched: Boolean?) = MangaViewModel.State.Success(
        manga = manga("current"),
        source = mockk(),
        isFromSource = false,
        chapters = emptyList(),
        availableScanlators = emptySet(),
        excludedScanlators = emptySet(),
        relatedMangaCollection = groups,
        relatedTitles = provider,
        isRelatedMangasFetched = fetched,
    )

    @Test
    fun `manga gets the extension, keyword, genre and provider tiers`() {
        val state = mangaState(
            listOf(
                RelatedManga.Success("", listOf(manga("genre")), isGenre = true),
                RelatedManga.Success("current", listOf(manga("keyword"), manga("extension"))),
                RelatedManga.Success("", listOf(manga("extension"))),
            ),
            fetched = true,
        )

        names(state.recommendations) { it.title } shouldBe
            listOf("extension", "keyword", "genre", "From a provider")
        state.isLoadingRecommendations shouldBe false
    }

    @Test
    fun `anime gets the extension, keyword, genre and provider tiers`() {
        val state = AnimeViewModel.State.Success(
            anime = anime("current"),
            source = mockk(),
            isFromSource = false,
            episodes = emptyList(),
            seasons = emptyList(),
            relatedAnimeCollection = listOf(
                RelatedAnime.Success("", listOf(anime("genre")), isGenre = true),
                RelatedAnime.Success("current", listOf(anime("keyword"))),
                RelatedAnime.Success("", listOf(anime("extension"))),
            ),
            relatedTitles = provider,
            isRelatedMangasFetched = true,
        )

        names(state.recommendations) { it.title } shouldBe
            listOf("extension", "keyword", "genre", "From a provider")
        state.isLoadingRecommendations shouldBe false
    }

    @Test
    fun `a long list from the source does not crowd out the providers, and no address is on it twice`() {
        val found = (1..30).map { manga("found $it") }
        val sameName = manga("found 1").copy(url = "/another")

        val state = mangaState(listOf(RelatedManga.Success("", found + sameName + found.first())), fetched = true)

        names(state.recommendations) { it.title } shouldBe found.map { it.title } + "found 1" + "From a provider"
    }

    @Test
    fun `the open entry is not recommended, another entry with its name is`() {
        val twin = manga("current").copy(url = "/another")

        val state = mangaState(listOf(RelatedManga.Success("", listOf(manga("current"), twin))), fetched = true)

        names(state.recommendations) { it.title } shouldBe listOf("current", "From a provider")
    }

    @Test
    fun `the page is loading until the tiers are done`() {
        mangaState(null, fetched = null).isLoadingRecommendations shouldBe true
        mangaState(null, fetched = false).isLoadingRecommendations shouldBe true
    }
}
