package tachiyomi.domain.history.manga.repository

import tachiyomi.core.common.preference.TriState
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.history.manga.model.MangaHistory
import tachiyomi.domain.history.manga.model.MangaHistoryEntry
import tachiyomi.domain.history.manga.model.MangaHistoryUpdate
import tachiyomi.domain.history.manga.model.MangaHistoryWithRelations

interface MangaHistoryRepository {

    fun getMangaHistory(query: String): Flow<List<MangaHistoryWithRelations>>

    fun getMangaHistoryEntries(
        query: String,
        unfinishedTitle: TriState = TriState.DISABLED,
        unfinishedItem: TriState = TriState.DISABLED,
        notInLibrary: TriState = TriState.DISABLED,
    ): Flow<List<MangaHistoryEntry>>

    suspend fun getLastMangaHistory(): MangaHistoryWithRelations?

    suspend fun getTotalReadDuration(): Long

    suspend fun getHistoryByMangaId(mangaId: Long): List<MangaHistory>

    suspend fun getHistoryByMangaIds(mangaIds: List<Long>): Map<Long, List<MangaHistory>>

    suspend fun resetMangaHistory(historyIds: Collection<Long>)

    suspend fun deleteAllMangaHistory(): Boolean

    suspend fun deleteResetHistory()

    suspend fun upsertMangaHistory(historyUpdate: MangaHistoryUpdate)
}
