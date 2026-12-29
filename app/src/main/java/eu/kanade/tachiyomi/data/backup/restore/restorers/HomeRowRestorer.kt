package eu.kanade.tachiyomi.data.backup.restore.restorers

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupHomeRow
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowOrder
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType

/**
 * Only adds the rows that are missing: nothing on the device is changed, removed or reordered. A device with no rows
 * of its own gets the order of the backup.
 */
@Inject
class HomeRowRestorer(
    private val store: HomeStore,
) {
    suspend operator fun invoke(rows: List<BackupHomeRow>) {
        if (rows.isEmpty()) return

        val current = store.rows()
        val keys = current.mapTo(HashSet()) { it.key }
        var next = HomeRowOrder.nextPosition(current)
        val added = mutableListOf<HomeRowSpec>()

        rows.forEach { row ->
            val type = HomeRowType.entries.firstOrNull { it.name == row.type } ?: return@forEach
            val search = row.savedSearch?.let {
                store.savedSearchId(
                    row.source,
                    it.name,
                    it.query.ifBlank { null },
                    it.filterList.takeUnless { filters -> filters.isBlank() || filters == "[]" },
                )
            }
            if (type == HomeRowType.SEARCH && search == null) return@forEach
            val person = row.person.ifBlank { null }
            val spec = HomeRowKeys.spec(type, row.source, search, person)
            if (!keys.add(spec.key)) return@forEach
            val position = when {
                row.position < 0 -> null
                current.isEmpty() -> row.position
                else -> next++
            }
            added += spec.copy(position = position, hidden = row.hidden)
        }
        store.save(added)
    }
}
