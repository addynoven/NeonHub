package eu.kanade.tachiyomi.data.download

/** A chapter or episode, as the folder names it may have been downloaded under. */
data class CleanupItem(val dirNames: List<String>, val removableAsRead: Boolean)

/** A library or browsed entry, as the folder names it may have been downloaded under. */
data class CleanupEntry(val dirNames: List<String>, val inLibrary: Boolean, val items: () -> List<CleanupItem>)

/**
 * What the download clean-up would delete inside one source folder, after Komikku's "clean up downloaded
 * chapters". Nothing is deleted here.
 *
 * Errs on the side of keeping: names are compared ignoring case, a folder shared by several entries is only
 * cleaned by what holds for all of them, and nothing inside a folder is touched while any of its entries has no
 * chapter list to compare with.
 */
fun <F> planCleanup(
    titleFolders: List<F>,
    entries: List<CleanupEntry>,
    name: (F) -> String,
    children: (F) -> List<F>,
    isDownload: (F) -> Boolean,
    removeRead: Boolean,
    removeNotInLibrary: Boolean,
): List<F> {
    val byName = buildMap<String, MutableList<CleanupEntry>> {
        entries.forEach { entry ->
            entry.dirNames.map { it.lowercase() }.distinct().forEach { getOrPut(it) { mutableListOf() }.add(entry) }
        }
    }

    return titleFolders.flatMap { folder ->
        val owners = byName[name(folder).lowercase()].orEmpty()
        if (owners.isEmpty() || (removeNotInLibrary && owners.none { it.inLibrary })) {
            return@flatMap listOf(folder)
        }
        val lists = owners.map { it.items() }
        if (lists.any { it.isEmpty() }) return@flatMap emptyList()

        val itemsByName = buildMap<String, MutableList<CleanupItem>> {
            lists.flatten().forEach { item ->
                item.dirNames.forEach { getOrPut(it.lowercase()) { mutableListOf() }.add(item) }
            }
        }
        children(folder).filter { child ->
            if (!isDownload(child)) return@filter false
            val items = itemsByName[name(child).lowercase()]
            items == null || (removeRead && items.all { it.removableAsRead })
        }
    }
}
