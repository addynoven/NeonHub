package eu.kanade.domain.easteregg

import dev.zacsweers.metro.Inject
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.easteregg.hasStoryInBothForms
import tachiyomi.domain.related.repository.AnimeRelatedTitlesRepository
import tachiyomi.domain.related.repository.MangaRelatedTitlesRepository

@Inject
class GoldenUnlock(
    private val uiPreferences: UiPreferences,
    private val animeRepository: AnimeRelatedTitlesRepository,
    private val mangaRepository: MangaRelatedTitlesRepository,
) {

    /** Unlocks the golden icon for good once a story was both watched and read. Local data only. */
    suspend fun check() = withIOContext {
        if (uiPreferences.goldenUnlocked.get()) return@withIOContext
        if (hasStoryInBothForms(animeRepository.getWatchedStoryLinks(), mangaRepository.getReadStoryLinks())) {
            uiPreferences.goldenUnlocked.set(true)
        }
    }
}
