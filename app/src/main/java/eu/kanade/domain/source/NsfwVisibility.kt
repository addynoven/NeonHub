package eu.kanade.domain.source

import mihon.domain.extension.model.ContentWarning

/**
 * Komikku-style NSFW toggle: the "show NSFW sources" preference hides 18+ entries from the
 * Sources and Extensions lists, and the "NSFW only" action narrows the lists to 18+ entries.
 */
fun isNsfwVisible(isNsfw: Boolean, showNsfw: Boolean, nsfwOnly: Boolean): Boolean {
    if (isNsfw && !showNsfw) return false
    return !nsfwOnly || isNsfw
}

fun ContentWarning.isNsfw(): Boolean = this == ContentWarning.NSFW
