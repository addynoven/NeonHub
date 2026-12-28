package mihon.feature.migration.config

// KMK -->

/**
 * The "Selected" and "Available" sections of the migration sources, as in Komikku. Selected ones are in their migration
 * order. [query] is a comma separated list of names or source ids.
 */
internal fun <T> migrationSourceSections(
    sources: List<T>,
    includedIds: List<Long>,
    query: String,
    id: (T) -> Long,
    name: (T) -> String,
): Pair<List<T>, List<T>> {
    val terms = query.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val matching = if (terms.isEmpty()) {
        sources
    } else {
        sources.filter { source ->
            terms.any { name(source).contains(it, ignoreCase = true) || id(source) == it.toLongOrNull() }
        }
    }
    val byId = matching.associateBy(id)
    val selected = includedIds.mapNotNull(byId::get)
    val included = includedIds.toHashSet()
    return selected to matching.filterNot { id(it) in included }
}

/** Puts [fromId] where [toId] is in the migration order. Returns [includedIds] unchanged if either is not selected. */
internal fun moveMigrationSource(includedIds: List<Long>, fromId: Long, toId: Long): List<Long> {
    val from = includedIds.indexOf(fromId)
    val to = includedIds.indexOf(toId)
    if (from == -1 || to == -1) return includedIds
    return includedIds.toMutableList().apply { add(to, removeAt(from)) }
}
// KMK <--
