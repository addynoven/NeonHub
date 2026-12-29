package tachiyomi.domain.home

import tachiyomi.domain.library.service.LewdChecker

/** What Home leaves out while "Show adult titles on Home" is off. */
object HomeAdult {

    /**
     * Whether a title is left out. Adult is an extension marked NSFW, or what [LewdChecker] says of the source's name
     * and the genres: a built-in source has no extension to carry the mark. On Home "Mature" alone is not adult.
     */
    fun hides(showAdult: Boolean, nsfwSource: Boolean, sourceName: String?, genres: List<String>?): Boolean =
        !showAdult &&
            (nsfwSource || LewdChecker.isLewd(sourceName, genres?.map { it.replace("mature", "", ignoreCase = true) }))

    /** Only the rows the app fills by itself are filtered; a row the user added keeps all its covers. */
    fun filtersRow(type: HomeRowType): Boolean = type.isAutomatic
}
