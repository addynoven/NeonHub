package exh.favorites

/** A gallery's identity on the site. */
data class GalleryId(val gid: String, val token: String) {
    val url: String get() = "/g/$gid/$token/"

    companion object {
        private val GALLERY_PATH = Regex("""/g/(\d+)/([0-9a-f]{10})""")

        fun fromUrl(url: String): GalleryId? =
            GALLERY_PATH.find(url)?.let { GalleryId(it.groupValues[1], it.groupValues[2]) }
    }
}

/** A gallery in one of the account's ten favourites folders, on the site or in the last agreed state. */
data class EhFavorite(val id: GalleryId, val title: String, val folder: Int)

/** A gallery in the library. [folder] is `null` when it is in no category that stands for a folder. */
data class LocalGallery(val id: GalleryId, val title: String, val folder: Int?)

/** What a sync has to do. Removals and moves on the account use the ids the account knows. */
data class SyncPlan(
    val addLocal: List<EhFavorite> = emptyList(),
    val moveLocal: List<EhFavorite> = emptyList(),
    val removeLocal: List<GalleryId> = emptyList(),
    val addRemote: List<EhFavorite> = emptyList(),
    val moveRemote: List<EhFavorite> = emptyList(),
    val removeRemote: List<EhFavorite> = emptyList(),
) {
    val remoteChanges: Int get() = addRemote.size + moveRemote.size + removeRemote.size
}

/**
 * Three way comparison of the library and the account against [snapshot], what both agreed on last time.
 * Nothing is ever removed because the snapshot is empty: without it everything counts as new.
 *
 * [aliases] maps a replaced gallery to its newer version, so that an update is not read as a removal.
 */
class FavoritesDiff(private val aliases: Map<GalleryId, GalleryId> = emptyMap()) {

    /** The newest known version of [id]. */
    fun canonical(id: GalleryId): GalleryId {
        var current = id
        val seen = mutableSetOf(id)
        while (true) {
            val next = aliases[current] ?: return current
            if (!seen.add(next)) return current
            current = next
        }
    }

    fun plan(snapshot: List<EhFavorite>, local: List<LocalGallery>, remote: List<EhFavorite>): SyncPlan {
        val old = byCanonical(snapshot) { it.id }
        val here = byCanonical(local) { it.id }
        val there = byCanonical(remote) { it.id }

        val addLocal = mutableListOf<EhFavorite>()
        val moveLocal = mutableListOf<EhFavorite>()
        val removeLocal = mutableListOf<GalleryId>()
        val addRemote = mutableListOf<EhFavorite>()
        val moveRemote = mutableListOf<EhFavorite>()
        val removeRemote = mutableListOf<EhFavorite>()

        for (key in old.keys + here.keys + there.keys) {
            val before = old[key]?.folder
            val mine = here[key]
            val theirs = there[key]
            val remoteFolder = theirs?.folder

            // Taken out of every folder category but still in the library: never a removal
            if (mine != null && mine.folder == null) {
                if (theirs != null && theirs.folder != before) moveLocal += theirs.copy(id = key)
                continue
            }

            val localFolder = mine?.folder
            fun takeRemote() {
                when {
                    theirs == null -> removeLocal += key
                    mine == null -> addLocal += theirs
                    else -> moveLocal += theirs.copy(id = key)
                }
            }
            fun takeLocal() {
                when {
                    mine == null -> remote.filter { canonical(it.id) == key }.forEach { removeRemote += it }
                    theirs == null -> addRemote += EhFavorite(mine.id, mine.title, localFolder!!)
                    else -> moveRemote += theirs.copy(folder = localFolder!!)
                }
            }
            when {
                localFolder == remoteFolder -> Unit
                localFolder == before -> takeRemote()
                remoteFolder == before -> takeLocal()
                // Both changed: a move wins over a removal, and between two moves the account wins
                theirs == null -> takeLocal()
                else -> takeRemote()
            }
        }

        // An empty library is more likely lost than emptied on purpose
        val safeRemovals = if (local.isEmpty()) emptyList() else removeRemote
        return SyncPlan(addLocal, moveLocal, removeLocal, addRemote, moveRemote, safeRemovals)
    }

    /**
     * The state to remember after a sync. A gallery the two sides still disagree about keeps its old state, so
     * that the change waiting on it (uploads off, or a failed request) is seen again next time.
     */
    fun agreed(snapshot: List<EhFavorite>, local: List<LocalGallery>, remote: List<EhFavorite>): List<EhFavorite> {
        val old = byCanonical(snapshot) { it.id }
        val here = byCanonical(local) { it.id }
        val there = byCanonical(remote) { it.id }

        return (old.keys + here.keys + there.keys).mapNotNull { key ->
            val mine = here[key]
            val theirs = there[key]
            when {
                mine == null && theirs == null -> null
                mine != null && mine.folder == null -> theirs
                mine != null && theirs != null && mine.folder == theirs.folder -> theirs
                else -> old[key]
            }
        }
    }

    /** One per gallery; of two versions of the same one, the newest. */
    private fun <T> byCanonical(items: List<T>, id: (T) -> GalleryId): Map<GalleryId, T> =
        items.groupBy { canonical(id(it)) }
            .mapValues { (key, versions) -> versions.firstOrNull { id(it) == key } ?: versions.first() }
}
