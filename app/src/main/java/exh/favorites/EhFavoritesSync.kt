package exh.favorites

import eu.kanade.tachiyomi.network.HttpException
import exh.util.ThrottleManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex

/** The sync and the update checker both rewrite library entries, so only one of them runs at a time. */
object EhToolsLock {
    val mutex = Mutex()
}

sealed interface EhSyncProgress {
    data object Downloading : EhSyncProgress
    data class AddingToLibrary(val index: Int, val total: Int, val title: String) : EhSyncProgress
    data class Uploading(val index: Int, val total: Int, val title: String) : EhSyncProgress
    data object Checking : EhSyncProgress
}

data class EhSyncResult(
    val addedToLibrary: Int,
    val movedInLibrary: Int,
    val removedFromLibrary: Int,
    val uploaded: Int,
    /** Account changes held back because uploading is off. */
    val notUploaded: Int,
    /** Galleries that failed or whose change the account did not show afterwards. */
    val errors: List<String>,
)

/** A gallery in more than one folder category has no single folder to sync to. */
class EhMultipleFoldersException(val title: String, val categories: List<String>) : Exception(title)

/**
 * Two way sync of the library and the account's favourites, after Komikku's FavoritesSyncHelper.
 *
 * Everything is read before anything changes, and the agreed state is only saved after the last step, so a sync
 * that stops half way never leads to a removal in the next one.
 */
class EhFavoritesSync(
    private val api: EhFavoritesApi,
    private val store: EhFavoritesStore,
    /** Adds a gallery to the library and returns its entry, `null` when the site no longer has it. */
    private val addGallery: suspend (EhFavorite) -> Long?,
    private val throttle: suspend () -> Unit = ThrottleManager().let { it::throttle },
) {
    suspend fun run(
        upload: Boolean,
        lenient: Boolean,
        onProgress: (EhSyncProgress) -> Unit = {},
    ): EhSyncResult {
        onProgress(EhSyncProgress.Downloading)
        val account = api.fetchAll(throttle)

        val folders = store.folderCategories(account.folders).toMutableMap()
        val diff = FavoritesDiff(store.aliases())
        val snapshot = store.snapshot()
        val library = store.libraryGalleries()
        val plan = diff.plan(snapshot, localGalleries(library, folders), account.entries)
        val entries = library.groupBy { diff.canonical(it.id) }
        val errors = mutableListOf<String>()

        suspend fun categoryOf(folder: Int) = folders.getOrPut(folder) {
            store.createFolderCategory(folder, account.folders[folder])
        }

        plan.removeLocal.forEach { id ->
            entries[id].orEmpty().forEach { store.removeFromLibrary(it.mangaId, folders.values) }
        }
        plan.moveLocal.forEach { favorite ->
            val categoryId = categoryOf(favorite.folder)
            entries[favorite.id].orEmpty().forEach { store.moveToCategory(it.mangaId, categoryId, folders.values) }
        }
        var added = 0
        plan.addLocal.forEachIndexed { index, favorite ->
            onProgress(EhSyncProgress.AddingToLibrary(index + 1, plan.addLocal.size, favorite.title))
            attempt(favorite, lenient, errors) {
                throttle()
                val mangaId = addGallery(favorite) ?: return@attempt
                store.moveToCategory(mangaId, categoryOf(favorite.folder), folders.values)
                added++
            }
        }

        var uploaded = 0
        var after = account.entries
        if (upload && plan.remoteChanges > 0) {
            if (plan.removeRemote.isNotEmpty()) {
                throttle()
                api.remove(plan.removeRemote.map { it.id })
            }
            val puts = plan.addRemote + plan.moveRemote
            puts.forEachIndexed { index, favorite ->
                onProgress(EhSyncProgress.Uploading(index + 1, puts.size, favorite.title))
                attempt(favorite, lenient, errors) {
                    throttle()
                    api.put(favorite.id, favorite.folder)
                }
            }

            // A 200 does not mean the site did it, so look again
            onProgress(EhSyncProgress.Checking)
            after = api.fetchAll(throttle).entries
            val now = after.associateBy { it.id }
            val done = puts.filter { now[it.id]?.folder == it.folder } +
                plan.removeRemote.filter { it.id !in now }
            uploaded = done.size
            (puts + plan.removeRemote).filterNot { it in done }.forEach {
                if (it.title !in errors) errors += it.title
            }
        }

        val local = localGalleries(store.libraryGalleries(), folders)
        store.saveSnapshot(diff.agreed(snapshot, local, after))

        return EhSyncResult(
            addedToLibrary = added,
            movedInLibrary = plan.moveLocal.size,
            removedFromLibrary = plan.removeLocal.size,
            uploaded = uploaded,
            notUploaded = if (upload) 0 else plan.remoteChanges,
            errors = errors,
        )
    }

    /**
     * Runs one gallery's step. A failure stops the sync unless [lenient] is on; an unreadable or logged out
     * page always stops it.
     */
    private suspend fun attempt(
        favorite: EhFavorite,
        lenient: Boolean,
        errors: MutableList<String>,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (!lenient) throw e
            errors += favorite.title
        } catch (e: java.io.IOException) {
            if (!lenient) throw e
            errors += favorite.title
        }
    }

    private suspend fun localGalleries(
        library: List<LibraryGallery>,
        folders: Map<Int, Long>,
    ): List<LocalGallery> = library.map { gallery ->
        val found = folders.filterValues { it in gallery.categories }.keys
        if (found.size > 1) throw EhMultipleFoldersException(gallery.title, store.categoryNames(gallery.mangaId))
        LocalGallery(gallery.id, gallery.title, found.firstOrNull())
    }
}
