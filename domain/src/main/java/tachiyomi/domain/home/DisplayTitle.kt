package tachiyomi.domain.home

import tachiyomi.domain.track.SearchTitle

/**
 * The short form of a title for Home to show: gallery tags such as "[artist]", "(C92)" or "[English]" go, and of
 * "Japanese | English" the last name stays. For display only, never for matching, keys, searches or navigation.
 */
object DisplayTitle {

    private val PIPE = Regex("[|｜¦│‖]")

    fun of(title: String): String =
        if (PIPE.containsMatchIn(title)) SearchTitle.parts(title).last() else SearchTitle.clean(title)
}
