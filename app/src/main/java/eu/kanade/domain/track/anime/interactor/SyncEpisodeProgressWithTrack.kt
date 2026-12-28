package eu.kanade.domain.track.anime.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.itemsBehindTracker
import eu.kanade.domain.track.anime.model.toDbTrack
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.toEpisodeUpdate
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.domain.track.anime.model.AnimeTrack
import kotlin.math.max

@Inject
class SyncEpisodeProgressWithTrack(
    private val updateEpisode: UpdateEpisode,
    private val insertTrack: InsertAnimeTrack,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
) {

    suspend fun await(
        animeId: Long,
        remoteTrack: AnimeTrack,
        service: AnimeTracker,
    ) {
        if (service !is EnhancedAnimeTracker) {
            return
        }

        val sortedEpisodes = getEpisodesByAnimeId.await(animeId)
            .sortedBy { it.episodeNumber }
            .filter { it.isRecognizedNumber }

        val episodeUpdates = sortedEpisodes
            .filter { episode -> episode.episodeNumber <= remoteTrack.lastEpisodeSeen && !episode.seen }
            .map { it.copy(seen = true).toEpisodeUpdate() }

        // only take into account continuous watching
        val localLastSeen = sortedEpisodes.takeWhile { it.seen }.lastOrNull()?.episodeNumber ?: 0F
        val lastSeen = max(remoteTrack.lastEpisodeSeen, localLastSeen.toDouble())
        val updatedTrack = remoteTrack.copy(lastEpisodeSeen = lastSeen)

        try {
            service.update(updatedTrack.toDbTrack())
            updateEpisode.awaitAll(episodeUpdates)
            insertTrack.await(updatedTrack)
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
    }

    // KMK -->

    /**
     * Sync episode progress with a tracker that isn't an [EnhancedAnimeTracker].
     *
     * @return the episode the entry is now seen up to, if anything was marked as seen.
     */
    suspend fun sync(animeId: Long, remoteTrack: AnimeTrack, service: AnimeTracker): Int? {
        val episodes = getEpisodesByAnimeId.await(animeId)
            .sortedByDescending { it.sourceOrder }
            .filter { it.isRecognizedNumber }

        val episodeUpdates = itemsBehindTracker(
            episodes,
            remoteTrack.lastEpisodeSeen,
            number = { it.episodeNumber },
            done = { it.seen },
        )
            .map { it.copy(seen = true).toEpisodeUpdate() }

        // only take into account continuous watching
        val localLastSeen = episodes.sortedBy { it.episodeNumber }
            .takeWhile { it.seen }.lastOrNull()?.episodeNumber ?: 0.0
        val lastSeen = max(remoteTrack.lastEpisodeSeen, localLastSeen)

        try {
            if (lastSeen > remoteTrack.lastEpisodeSeen) {
                val updatedTrack = remoteTrack.copy(lastEpisodeSeen = lastSeen)
                service.update(updatedTrack.toDbTrack())
                insertTrack.await(updatedTrack)
            }
            if (episodeUpdates.isNotEmpty()) {
                updateEpisode.awaitAll(episodeUpdates)
                return lastSeen.toInt()
            }
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
        return null
    }
    // KMK <--
}
