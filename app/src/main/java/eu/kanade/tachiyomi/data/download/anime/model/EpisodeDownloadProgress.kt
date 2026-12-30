package eu.kanade.tachiyomi.data.download.anime.model

/**
 * What an episode's download indicator shows: how much is downloaded or, once it is, converted.
 *
 * @property isFinishing all of that is done, and the file is still being checked, saved or moved.
 */
data class EpisodeDownloadProgress(
    val percent: Int = 0,
    val isConverting: Boolean = false,
    val isFinishing: Boolean = false,
)

val AnimeDownload.episodeProgress: EpisodeDownloadProgress
    get() = episodeProgressOf(progress, conversion)

fun episodeProgressOf(progress: Int, conversion: Float?): EpisodeDownloadProgress {
    val percent = conversion?.let { (it * 100).toInt() } ?: progress
    return if (percent >= 100) {
        EpisodeDownloadProgress(100, isFinishing = true)
    } else {
        EpisodeDownloadProgress(percent, isConverting = conversion != null)
    }
}
