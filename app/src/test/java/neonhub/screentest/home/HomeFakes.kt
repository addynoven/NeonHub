package neonhub.screentest.home

import eu.kanade.tachiyomi.ui.home.rows.HomeBanner
import eu.kanade.tachiyomi.ui.home.rows.HomeCard
import eu.kanade.tachiyomi.ui.home.rows.HomeContent
import eu.kanade.tachiyomi.ui.home.rows.HomeRow
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.HomeRowKeys

/** Made-up titles: nothing from anyone's library goes into a test or a picture. */
object Invented {
    const val SOURCE = 4_100L
    const val SOURCE_NAME = "Paper Harbor"

    val titles = listOf(
        "The Lantern Keeper's Apprentice",
        "Orchard of Glass",
        "Seven Winters in Vellmar",
        "My Neighbour Is a Retired Comet",
        "Clockwork Tea Society",
        "Saltwater Cartographers",
        "A Quiet Week on the Moon",
        "The Ninth Umbrella",
        "Rooftop Beekeepers",
    )

    /** A gallery name as an adult-free extension might give it: group, convention, two languages and tags. */
    const val GALLERY_TITLE =
        "[Moon Rabbit Workshop (Aki Toru)] Tsukiakari no Shiori | The Extremely Long Account of a Librarian Who " +
            "Catalogues Moonlight Across Seventeen Provinces (C101) [English] [Digital]"

    fun card(title: String, label: BecauseLabel? = null) =
        HomeCard(title, isAnime = false, coverUrl = "fake://$title", source = SOURCE, url = "/$title", label = label)

    val banner = HomeBanner(
        isAnime = false,
        isNovel = false,
        entryId = 1,
        itemId = 12,
        title = titles[0],
        itemName = "Chapter 12",
        itemNumber = 12.0,
        cover = MangaCover(1, SOURCE, true, "fake://banner", 0),
        page = 8,
    )

    fun rowSpec(type: HomeRowType) = HomeRowKeys.spec(type, SOURCE)

    val becauseSpec: HomeRowSpec =
        HomeRowKeys.spec(HomeRowType.BECAUSE, SOURCE, person = "/lantern")

    val content = HomeContent(
        banner = banner,
        rows = listOf(
            HomeRow(HomeRowKeys.spec(HomeRowType.CONTINUE)),
            HomeRow(
                becauseSpec,
                becauseTitle = titles[0],
                grid = true,
                cards = listOf(
                    card(titles[1], BecauseLabel.SEQUEL),
                    card(titles[2], BecauseLabel.SIDE_STORY),
                    card(titles[3]),
                    card(titles[4]),
                    card(titles[5]),
                    card(titles[6]),
                ),
            ),
            HomeRow(rowSpec(HomeRowType.POPULAR), sourceName = SOURCE_NAME, cards = titles.takeLast(5).map(::card)),
            HomeRow(rowSpec(HomeRowType.LATEST), sourceName = SOURCE_NAME, cards = titles.take(5).map(::card)),
        ),
    )

    fun viewModel(state: NeonHomeViewModel.State): NeonHomeViewModel = mockk(relaxed = true) {
        every { this@mockk.state } returns MutableStateFlow(state)
    }
}
