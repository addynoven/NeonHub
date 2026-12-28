package eu.kanade.domain.ui.model

import eu.kanade.tachiyomi.ui.home.TopLevelRoute

enum class RecentsSection { UPDATES, HISTORY }

enum class RecentsMedium { WATCH, READ }

/** The four tabs of the combined Recents screen, in the order they are drawn. */
enum class RecentsPage(val section: RecentsSection, val medium: RecentsMedium) {
    UPDATES_WATCH(RecentsSection.UPDATES, RecentsMedium.WATCH),
    UPDATES_READ(RecentsSection.UPDATES, RecentsMedium.READ),
    HISTORY_WATCH(RecentsSection.HISTORY, RecentsMedium.WATCH),
    HISTORY_READ(RecentsSection.HISTORY, RecentsMedium.READ),
}

/** A shortcut or notification asking for a page. A null [medium] keeps the one the user last looked at. */
data class RecentsRequest(val section: RecentsSection, val medium: RecentsMedium? = null)

/** The tabs of the content types switched on. With none of them on (only Live TV), all four stay. */
fun recentsPages(visibility: ContentVisibility): List<RecentsPage> = RecentsPage.entries
    .filter {
        when (it.medium) {
            RecentsMedium.WATCH -> visibility.anime
            RecentsMedium.READ -> visibility.showReadLibraryTab
        }
    }
    .ifEmpty { RecentsPage.entries }

/** The page [request] points at among [pages], or the closest one still shown. */
fun recentsPage(pages: List<RecentsPage>, last: RecentsPage, request: RecentsRequest? = null): RecentsPage {
    val section = request?.section ?: last.section
    val medium = request?.medium ?: last.medium
    return pages.firstOrNull { it.section == section && it.medium == medium }
        ?: pages.firstOrNull { it.section == section }
        ?: pages.first()
}

/**
 * The route [NavStyle] keeps out of the bar. Combined, Updates and History are one tab, so moving either of them to
 * More would take both with it: neither moves.
 */
fun NavStyle.movedToMore(combined: Boolean): TopLevelRoute? =
    moreTab.takeUnless { combined && (it == TopLevelRoute.Updates || it == TopLevelRoute.History) }

/** Bottom bar and side rail entries. */
fun NavStyle.barTabs(combined: Boolean): List<TopLevelRoute> {
    if (!combined) return tabs
    val moved = movedToMore(combined = true)
    return listOf(
        TopLevelRoute.Home,
        TopLevelRoute.AnimeLibrary,
        TopLevelRoute.MangaLibrary,
        TopLevelRoute.Updates,
        TopLevelRoute.Browse,
        TopLevelRoute.More,
    ).filter { it != moved }
}
