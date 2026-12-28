package tachiyomi.domain.history.anime.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.history.anime.model.AnimeHistory
import tachiyomi.domain.history.anime.model.AnimeHistoryEntry
import tachiyomi.domain.history.anime.model.AnimeHistoryUpdate
import tachiyomi.domain.history.anime.model.AnimeHistoryWithRelations

interface AnimeHistoryRepository {

    fun getAnimeHistory(query: String): Flow<List<AnimeHistoryWithRelations>>

    fun getAnimeHistoryEntries(
        query: String,
        unfinishedTitle: TriState = TriState.DISABLED,
        unfinishedItem: TriState = TriState.DISABLED,
        notInLibrary: TriState = TriState.DISABLED,
    ): Flow<List<AnimeHistoryEntry>>

    suspend fun getLastAnimeHistory(): AnimeHistoryWithRelations?

    suspend fun resetAnimeHistory(historyIds: Collection<Long>)

    suspend fun getHistoryByAnimeId(animeId: Long): List<AnimeHistory>

    suspend fun getHistoryByAnimeIds(animeIds: List<Long>): Map<Long, List<AnimeHistory>>

    suspend fun deleteAllAnimeHistory(): Boolean

    suspend fun upsertAnimeHistory(historyUpdate: AnimeHistoryUpdate)
}
