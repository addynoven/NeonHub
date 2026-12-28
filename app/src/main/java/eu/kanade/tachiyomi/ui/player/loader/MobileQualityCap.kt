package eu.kanade.tachiyomi.ui.player.loader

import android.content.Context
import android.net.NetworkCapabilities
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.util.system.connectivityManager
import mihon.app.di.appGraph

/**
 * The stream quality cap used on mobile data, the video counterpart of the image data saver.
 * A cap is a height such as 720; 0 is no cap. Downloads are never capped.
 */
object MobileQualityCap {

    /** The cap to apply right now: 0 when it's off or the connection isn't mobile data. */
    fun active(context: Context): Int {
        val cap = context.applicationContext.appGraph.playerPreferences.mobileQualityCap().get()
        if (cap <= 0) return 0
        val manager = context.connectivityManager
        val capabilities = manager.activeNetwork?.let(manager::getNetworkCapabilities) ?: return 0
        return if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) cap else 0
    }

    fun heightOf(title: String): Int? = VideoOptionPriority.qualityOf(title)?.removeSuffix("p")?.toIntOrNull()

    fun exceeds(height: Int?, cap: Int): Boolean = cap > 0 && height != null && height > cap

    /**
     * [videos] with those over [cap] moved last, smallest first, so the closest one is taken when none fit.
     * Videos of unknown quality count as fitting. An over-cap video loses the extension's preferred mark
     * when another one fits.
     */
    fun sort(videos: List<Video>, cap: Int): List<Video> {
        if (cap <= 0) return videos
        val (over, fitting) = videos.partition { exceeds(it.height(), cap) }
        if (over.isEmpty()) return videos
        val sorted = over.sortedBy { it.height() }
        return fitting + if (fitting.isEmpty()) {
            sorted
        } else {
            sorted.map { if (it.preferred) it.copy(preferred = false) else it }
        }
    }

    /** mpv's `hls-bitrate` for adaptive streams, in bits per second. */
    fun hlsBitrate(cap: Int): Int = when {
        cap <= 360 -> 1_200_000
        cap <= 480 -> 2_000_000
        cap <= 720 -> 4_000_000
        else -> 8_000_000
    }

    private fun Video.height(): Int? = resolution ?: heightOf(videoTitle)
}
