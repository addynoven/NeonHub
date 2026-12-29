package neonhub.screentest.home

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.ui.home.rows.ForYouViewModel
import eu.kanade.tachiyomi.ui.home.rows.HomeBanner
import eu.kanade.tachiyomi.ui.home.rows.HomeCard
import eu.kanade.tachiyomi.ui.home.rows.HomeContent
import eu.kanade.tachiyomi.ui.home.rows.HomeRow
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import neonhub.screentest.FakePreferenceStore
import neonhub.screentest.Invented
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType

object HomeFakes {
    const val SOURCE = Invented.MANGA_SOURCE

    fun card(title: String, label: BecauseLabel? = null) =
        HomeCard(title, isAnime = false, coverUrl = "fake://$title", source = SOURCE, url = "/$title", label = label)

    val banner = HomeBanner(
        isAnime = false,
        isNovel = false,
        entryId = 1,
        itemId = 12,
        title = Invented.titles[0],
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
                becauseTitle = Invented.titles[0],
                grid = true,
                cards = listOf(
                    card(Invented.titles[1], BecauseLabel.SEQUEL),
                    card(Invented.titles[2], BecauseLabel.SIDE_STORY),
                    card(Invented.titles[3]),
                    card(Invented.titles[4]),
                    card(Invented.titles[5]),
                    card(Invented.titles[6]),
                ),
            ),
            HomeRow(
                rowSpec(HomeRowType.POPULAR),
                sourceName = Invented.SOURCE_NAME,
                cards = Invented.titles.takeLast(5).map(::card),
            ),
            HomeRow(
                rowSpec(HomeRowType.LATEST),
                sourceName = Invented.SOURCE_NAME,
                cards = Invented.titles.take(5).map(::card),
            ),
        ),
    )

    /** The "For you" part with nothing saved and nothing left to ask for. */
    fun forYou(): ForYouViewModel = mockk(relaxed = true) {
        every { state } returns MutableStateFlow(ForYouViewModel.State(ready = true, more = false))
        every { enabled } returns UiPreferences(FakePreferenceStore()).showHomeForYou
        every { hasHidden } returns flowOf(false)
    }

    fun viewModel(state: NeonHomeViewModel.State): NeonHomeViewModel = mockk(relaxed = true) {
        every { this@mockk.state } returns MutableStateFlow(state)
        every { showAdult } returns UiPreferences(FakePreferenceStore()).showHomeAdult
    }
}
