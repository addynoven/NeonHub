package eu.kanade.tachiyomi.ui.player.subtitle

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.util.system.toast
import `is`.xyz.mpv.MPV
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import okhttp3.Headers
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.presentation.core.components.material.padding
import java.io.File
import kotlin.math.roundToInt

/** One-tap ways to set the delay of the primary subtitle. [onSynced] gets the new delay in milliseconds. */
@Composable
fun SubtitleSyncButtons(mpv: MPV, onSynced: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var matching by remember { mutableStateOf(false) }
    fun currentDelayMs() = ((mpv.getPropertyDouble("sub-delay") ?: 0.0) * 1000).roundToInt()

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.MaterialTheme.padding.small)) {
            // mpv shifts the delay so the neighbouring line shows now: tap when you hear it
            OutlinedButton(onClick = {
                mpv.command("sub-step", "-1")
                onSynced(currentDelayMs())
            }) {
                Text("Previous line now")
            }
            OutlinedButton(onClick = {
                mpv.command("sub-step", "1")
                onSynced(currentDelayMs())
            }) {
                Text("Next line now")
            }
        }
        OutlinedButton(
            enabled = !matching,
            onClick = {
                matching = true
                scope.launch {
                    val delay = runCatching { withIOContext { matchToOtherTrack(context, mpv) } }.getOrNull()
                    matching = false
                    if (delay == null) {
                        context.toast("Couldn't match: needs another subtitle track from this video")
                    } else {
                        onSynced(delay)
                        context.toast("Subtitle shifted by ${delay / 1000.0} s")
                    }
                }
            },
        ) {
            Text(if (matching) "Matching…" else "Auto sync to another track")
        }
    }
}

/** The delay that lines the selected subtitle file up with any other subtitle file loaded for the video. */
internal suspend fun matchToOtherTrack(context: Context, mpv: MPV): Int? {
    val selected = mpv.getPropertyString("current-tracks/sub/external-filename") ?: return null
    val count = mpv.getPropertyInt("track-list/count") ?: return null
    // Some sources refuse their subtitle files without the headers the player sends
    val headers = parseHeaderFields(mpv.getPropertyString("http-header-fields").orEmpty())
    val own = SubtitleSync.parse(read(context, selected, headers) ?: return null)
    return (0 until count)
        .asSequence()
        .filter { mpv.getPropertyString("track-list/$it/type") == "sub" }
        .mapNotNull { mpv.getPropertyString("track-list/$it/external-filename") }
        .filter { it != selected }
        .toList()
        .take(3)
        .firstNotNullOfOrNull { path ->
            read(context, path, headers)?.let { SubtitleSync.delayMs(own, SubtitleSync.parse(it)) }
        }
}

private suspend fun read(context: Context, path: String, headers: Headers): String? = runCatching {
    when {
        path.startsWith("http") ->
            context.appGraph.networkHelper.client.newCall(GET(path, headers)).awaitSuccess().use { it.body.string() }

        path.startsWith("content://") ->
            context.contentResolver.openInputStream(android.net.Uri.parse(path))?.use { it.reader().readText() }

        // A file picked from the phone is handed to mpv as an open descriptor
        path.startsWith("fd://") -> File("/proc/self/fd/${path.removePrefix("fd://")}").readText()

        else -> File(path).readText()
    }
}.getOrNull()

/** Reads back mpv's "Name: value,Name: value" list, where commas inside a value are escaped. */
internal fun parseHeaderFields(fields: String): Headers =
    Headers.Builder().apply {
        fields.split(Regex("""(?<!\\),""")).forEach { field ->
            val name = field.substringBefore(':', "").trim()
            val value = field.substringAfter(':', "").replace("\\,", ",").trim()
            if (name.isNotEmpty()) runCatching { add(name, value) }
        }
    }.build()
