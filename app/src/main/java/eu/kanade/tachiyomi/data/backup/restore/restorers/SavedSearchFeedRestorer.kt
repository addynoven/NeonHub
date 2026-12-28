package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler

/**
 * Adapted from Komikku's SavedSearchRestorer and FeedRestorer. Only adds what is missing: nothing already on the
 * device is changed, removed or reordered.
 */
@Inject
class SavedSearchFeedRestorer(
    private val handler: AnimeDatabaseHandler,
) {
    suspend operator fun invoke(savedSearches: List<BackupSavedSearch>, feeds: List<BackupFeed>) {
        if (savedSearches.isEmpty() && feeds.isEmpty()) return

        handler.await(inTransaction = true) {
            val ids = saved_searchQueries.selectAll { id, source, name, query, filtersJson ->
                BackupSavedSearch(name, query.orEmpty(), filtersJson ?: "[]", source) to id
            }.awaitAsList().toMap().toMutableMap()

            suspend fun idOf(search: BackupSavedSearch): Long = ids[search] ?: saved_searchQueries.insert(
                search.source,
                search.name,
                search.query.ifBlank { null },
                search.filterList.takeUnless { it.isBlank() || it == "[]" },
            ).awaitAsOne().also { ids[search] = it }

            savedSearches.forEach { idOf(it) }

            val current = feed_saved_searchQueries.selectAll().awaitAsList()
                .mapTo(HashSet()) { Triple(it.source, it.global, it.saved_search) }
            feeds.forEach { feed ->
                val savedSearchId = feed.savedSearch?.let { idOf(it.copy(source = feed.source)) }
                if (current.add(Triple(feed.source, feed.global, savedSearchId))) {
                    feed_saved_searchQueries.insert(feed.source, savedSearchId, feed.global).awaitAsOne()
                }
            }
        }
    }
}
