package eu.kanade.domain.track.auto

import tachiyomi.domain.track.SearchTitle
import tachiyomi.domain.track.TrackerTitleSearch

/** Queries that ask a tracker for an id or the user's own list, and are not titles. */
private val COMMANDS = listOf("id:", "my:")

/** What the tracker search box starts with for an entry titled [title]. */
fun defaultTrackQuery(title: String) = SearchTitle.parts(title).first()

/** The names to search when the user asks for [query]: every name of the entry while the box is untouched. */
fun dialogSearchNames(
    query: String,
    title: String?,
    originalTitle: String?,
    description: String?,
): TrackerTitleSearch.Names {
    return when {
        COMMANDS.any { query.startsWith(it) } -> TrackerTitleSearch.Names(listOf(listOf(query)))

        title != null && query == defaultTrackQuery(title) ->
            entryTrackNames(title, originalTitle ?: title, description)

        else -> TrackerTitleSearch.names(query)
    }
}
