package eu.kanade.domain.track.auto

import tachiyomi.domain.track.SearchTitle
import tachiyomi.domain.track.TrackerTitleSearch

/** The names an entry can be listed by: the shown title, the source's own, and those in the description. */
fun entryTrackNames(title: String, originalTitle: String, description: String?): TrackerTitleSearch.Names {
    val alternatives = listOf(originalTitle) + SearchTitle.alternativeTitles(description)
    return TrackerTitleSearch.names(title, alternatives)
}

private val ADULT_GENRES = setOf("hentai", "adult", "18+", "pornographic")

fun hasAdultGenre(genres: List<String>?) = genres.orEmpty().any { it.trim().lowercase() in ADULT_GENRES }

fun isNovelType(publishingType: String) = publishingType.contains("novel", ignoreCase = true)
