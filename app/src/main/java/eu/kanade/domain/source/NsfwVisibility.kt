package eu.kanade.domain.source

import mihon.domain.extension.model.ContentWarning

/**
 * Komikku-style NSFW switch: the "hide NSFW sources" preference (off by default, so NSFW is shown)
 * removes 18+ entries from the Sources and Extensions lists, and the "Show only NSFW" action
 * narrows the lists to 18+ entries.
 */
fun isNsfwVisible(isNsfw: Boolean, hideNsfw: Boolean, nsfwOnly: Boolean): Boolean {
    if (isNsfw && hideNsfw) return false
    return !nsfwOnly || isNsfw
}

fun ContentWarning.isNsfw(): Boolean = this == ContentWarning.NSFW
