package eu.kanade.tachiyomi.ui.player.subtitle

import android.content.Context
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.ui.player.PlayerViewModel
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import eu.kanade.tachiyomi.util.system.toast
import mihon.app.di.appGraph
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import java.io.File
import java.util.Locale

/** Preferred subtitle languages from settings, else the phone's language, else English. */
fun subtitleLanguages(preferences: SubtitlePreferences): List<String> =
    preferences.preferredSubLanguages().get().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        .ifEmpty { listOf(Locale.getDefault().language, "en") }
        .map(OnlineSubtitles::languageCode)
        .distinct()

/** One tap: search, take the closest match, load it and line it up. */
fun PlayerViewModel.getBestOnlineSubtitle(context: Context, languages: List<String>) {
    viewModelScope.launchIO {
        withUIContext { context.toast("Looking for subtitles…") }
        val message = runCatching {
            val search = OnlineSubtitles(context.appGraph.networkHelper.client)
            val request = subtitleRequest() ?: error("Nothing is playing")
            val show = search.findShows(request).firstOrNull() ?: return@runCatching "No show called ${request.title}"
            val best = OnlineSubtitles.rank(search.subtitles(show), request.releaseName, languages)
                .firstOrNull { it.lang in languages }
                ?: return@runCatching "No subtitles in your language for ${show.name}"
            useOnlineSubtitle(context, best)
        }.getOrElse { "Couldn't get subtitles: ${it.message}" }
        withUIContext { context.toast(message) }
    }
}

/** Downloads [subtitle], selects it and tries to match its timing. Returns what to tell the user. */
suspend fun PlayerViewModel.useOnlineSubtitle(context: Context, subtitle: OnlineSubtitle): String {
    val search = OnlineSubtitles(context.appGraph.networkHelper.client)
    val file = search.download(subtitle, File(context.cacheDir, "online-subtitles"))
    mpv.setPropertyDouble("sub-delay", 0.0)
    mpv.command("sub-add", file.absolutePath, "select", subtitle.release, subtitle.lang)
    val delay = runCatching { matchToOtherTrack(context, mpv) }.getOrNull()
        ?: return "Subtitles added. If the timing is off, open the delay panel"
    mpv.setPropertyDouble("sub-delay", delay / 1000.0)
    return "Subtitles added and shifted by ${delay / 1000.0} s"
}
