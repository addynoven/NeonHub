package eu.kanade.domain.ui.model

import eu.kanade.tachiyomi.ui.home.TopLevelRoute

enum class RecentsSection { UPDATES, HISTORY }

enum class RecentsMedium { WATCH, READ }

/** What an entry in Recents is. Novels are manga entries of a plugin source. */
enum class RecentsKind { ANIME, MANGA, NOVEL }

/** The choice above the Recents list; [kind] is null for all of them. */
enum class RecentsChip(val kind: RecentsKind?) {
    ALL(null),
    ANIME(RecentsKind.ANIME),
    MANGA(RecentsKind.MANGA),
    NOVELS(RecentsKind.NOVEL),
}

/** A shortcut or notification asking for a side of Recents. A null [medium] leaves the chips alone. */
data class RecentsRequest(val section: RecentsSection, val medium: RecentsMedium? = null)

/** The kinds the user has switched on. With none of them on (only Live TV), all of them stay. */
fun recentsKinds(visibility: ContentVisibility): List<RecentsKind> = listOfNotNull(
    RecentsKind.ANIME.takeIf { visibility.anime },
    RecentsKind.MANGA.takeIf { visibility.manga },
    RecentsKind.NOVEL.takeIf { visibility.novels },
).ifEmpty { RecentsKind.entries }

/** The chips to offer; none while only one kind is on. */
fun recentsChips(kinds: List<RecentsKind>): List<RecentsChip> =
    if (kinds.size < 2) emptyList() else RecentsChip.entries.filter { it.kind == null || it.kind in kinds }

/** The kinds listed under [chip]. A chip for a kind since switched off shows everything that is on. */
fun recentsShown(kinds: List<RecentsKind>, chip: RecentsChip): Set<RecentsKind> =
    kinds.filter { chip.kind == null || it == chip.kind }.ifEmpty { kinds }.toSet()

/** The chip to open [medium] with: [current], unless it would hide what was asked for. */
fun recentsChipFor(current: RecentsChip, medium: RecentsMedium?): RecentsChip {
    val kind = current.kind ?: return current
    val asked = when (medium) {
        RecentsMedium.WATCH -> kind == RecentsKind.ANIME
        RecentsMedium.READ -> kind != RecentsKind.ANIME
        null -> true
    }
    return if (asked) current else RecentsChip.ALL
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
