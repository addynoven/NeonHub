package eu.kanade.tachiyomi.data.backup.create.creators

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler

/**
 * Adapted from Komikku's SavedSearchBackupCreator and FeedBackupCreator. Both tables are in the anime database and
 * hold the manga, anime and novel sources alike.
 */
@Inject
class SavedSearchFeedBackupCreator(
    private val handler: AnimeDatabaseHandler,
) {
    suspend fun savedSearches(): List<BackupSavedSearch> {
        return handler.awaitList {
            saved_searchQueries.selectAll { _, source, name, query, filtersJson ->
                BackupSavedSearch(name, query.orEmpty(), filtersJson ?: "[]", source)
            }
        }
    }

    suspend fun feeds(): List<BackupFeed> {
        return handler.awaitList {
            feed_saved_searchQueries.selectAllFeedWithSavedSearch { source, global, savedSearch, name, query, filters ->
                BackupFeed(
                    source = source,
                    global = global,
                    savedSearch = if (savedSearch != null && name != null) {
                        BackupSavedSearch(name, query.orEmpty(), filters ?: "[]", source)
                    } else {
                        null
                    },
                )
            }
        }
    }
}
