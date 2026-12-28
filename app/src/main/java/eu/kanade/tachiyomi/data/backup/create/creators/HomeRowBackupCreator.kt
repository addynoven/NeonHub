package eu.kanade.tachiyomi.data.backup.create.creators

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupHomeRow
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.HomeRowType

@Inject
class HomeRowBackupCreator(
    private val store: HomeStore,
) {
    suspend operator fun invoke(): List<BackupHomeRow> {
        val searches = store.savedSearches().associateBy { it.id }
        return store.rows()
            .sortedBy { it.position ?: Long.MAX_VALUE }
            .mapNotNull { row ->
                val search = row.savedSearch?.let { searches[it] }
                if (row.type == HomeRowType.SEARCH && search == null) return@mapNotNull null
                BackupHomeRow(
                    type = row.type.name,
                    source = row.source,
                    savedSearch = search?.let {
                        BackupSavedSearch(it.name, it.query.orEmpty(), it.filtersJson ?: "[]", it.source)
                    },
                    person = row.person.orEmpty(),
                    position = row.position ?: -1,
                    hidden = row.hidden,
                )
            }
    }
}
