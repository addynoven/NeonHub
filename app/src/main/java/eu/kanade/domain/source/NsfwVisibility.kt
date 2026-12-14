package eu.kanade.domain.source

import mihon.domain.extension.model.ContentWarning

/**
 * The 18 icon in Browse flips the "hide NSFW sources" preference (off by default, so NSFW is shown);
 * when on, 18+ entries are removed from the Sources and Extensions lists.
 */
fun isNsfwVisible(isNsfw: Boolean, hideNsfw: Boolean): Boolean = !(isNsfw && hideNsfw)

fun ContentWarning.isNsfw(): Boolean = this == ContentWarning.NSFW
