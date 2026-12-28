package eu.kanade.domain.ui.defaults

import eu.kanade.domain.ui.model.ContentVisibility

/** One group of suggested sources, as the setup step shows them. */
data class SuggestedSources(val key: String, val entries: List<ManagedEntry>)

/**
 * What the first-run setup would install for the ticked content types, grouped. Movies ride on the anime
 * tick. Groups without entries are left out, so an empty result means there is nothing to suggest.
 */
fun DefaultSourcesConfig.suggested(visibility: ContentVisibility): List<SuggestedSources> {
    val keys = buildList {
        if (visibility.manga) add(DefaultSourcesConfig.KEY_MANGA)
        if (visibility.anime) {
            add(DefaultSourcesConfig.KEY_ANIME)
            add(DefaultSourcesConfig.KEY_MOVIES)
        }
        if (visibility.novels) add(DefaultSourcesConfig.KEY_NOVELS)
    }
    return keys
        .map { SuggestedSources(it, entries(it).take(activeCount(it))) }
        .filter { it.entries.isNotEmpty() }
}

/** What is left of a pending setup. */
data class SetupPlan(
    val toInstall: List<ManagedEntry>,
    /** Entries that failed too often and are no longer tried. */
    val givenUp: List<ManagedEntry>,
) {
    val finished: Boolean get() = toInstall.isEmpty()
}

/**
 * Null when no setup is pending: nothing may be installed then, whatever the config says. [isInstalled]
 * must also be true for what this setup already installed once, so a removed extension does not come back.
 */
fun planSetup(
    pending: Boolean,
    config: DefaultSourcesConfig,
    visibility: ContentVisibility,
    dead: Set<String>,
    isInstalled: (ManagedEntry) -> Boolean,
): SetupPlan? {
    if (!pending) return null
    val (givenUp, wanted) = config.suggested(visibility)
        .flatMap { it.entries }
        .filterNot(isInstalled)
        .distinctBy { it.id }
        .partition { it.id in dead }
    return SetupPlan(toInstall = wanted, givenUp = givenUp)
}

/**
 * Counts consecutive failures per entry id. [threshold] in a row marks it dead; one success clears it.
 * Pure on purpose: the caller persists [snapshot].
 */
class SourceHealth(
    private val threshold: Int = 3,
    initial: Map<String, Int> = emptyMap(),
) {
    private val failures = initial.toMutableMap()

    fun success(id: String) {
        failures.remove(id)
    }

    fun failure(id: String) {
        failures[id] = (failures[id] ?: 0) + 1
    }

    fun isDead(id: String): Boolean = (failures[id] ?: 0) >= threshold

    fun dead(): Set<String> = failures.filterValues { it >= threshold }.keys

    fun reset() {
        failures.clear()
    }

    fun snapshot(): Map<String, Int> = failures.toMap()
}
