package eu.kanade.tachiyomi.ui.player.subtitle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.ui.player.PlayerViewModel
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.presentation.core.components.material.padding
import java.util.Locale

/** The long list: pick the show if the guess is wrong, then any subtitle for it. */
@Composable
fun OnlineSubtitleDialog(viewModel: PlayerViewModel, languages: List<String>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val search = remember { OnlineSubtitles(context.appGraph.networkHelper.client) }

    var request by remember { mutableStateOf<SubtitleRequest?>(null) }
    var title by remember { mutableStateOf("") }
    var season by remember { mutableStateOf("1") }
    var episode by remember { mutableStateOf("1") }
    var shows by remember { mutableStateOf(emptyList<SubtitleShow>()) }
    var show by remember { mutableStateOf<SubtitleShow?>(null) }
    var results by remember { mutableStateOf(emptyList<OnlineSubtitle>()) }
    var language by remember { mutableStateOf(languages.first()) }
    var status by remember { mutableStateOf("Searching…") }

    suspend fun open(chosen: SubtitleShow) {
        show = chosen
        season = chosen.season.toString()
        episode = chosen.episode.toString()
        status = "Searching…"
        results = emptyList()
        runCatching { withIOContext { search.subtitles(chosen) } }
            .onSuccess { found ->
                results = OnlineSubtitles.rank(found, request?.releaseName.orEmpty(), languages)
                if (found.none { it.lang == language }) language = results.firstOrNull()?.lang ?: language
                status = if (found.isEmpty()) "No subtitles for this episode" else ""
            }
            .onFailure { status = "Search failed: ${it.message}" }
    }

    suspend fun find(what: SubtitleRequest) {
        status = "Searching…"
        results = emptyList()
        shows = runCatching { withIOContext { search.findShows(what) } }.getOrDefault(emptyList())
        val first = shows.firstOrNull()
        if (first == null) status = "No show found. Try another name" else open(first)
    }

    LaunchedEffect(Unit) {
        val playing = viewModel.subtitleRequest()
        if (playing == null) {
            status = "Nothing is playing"
        } else {
            request = playing
            title = OnlineSubtitles.cleanTitle(playing.title)
            episode = playing.episode.toString()
            find(playing)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        modifier = Modifier.fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = season,
                            onValueChange = { season = it },
                            label = { Text("Season") },
                            singleLine = true,
                            modifier = Modifier.width(80.dp),
                        )
                        OutlinedTextField(
                            value = episode,
                            onValueChange = { episode = it },
                            label = { Text("Ep") },
                            singleLine = true,
                            modifier = Modifier.width(80.dp),
                        )
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val number = episode.toIntOrNull() ?: 1
                                    val typed = withIOContext { search.searchByTitle(title, number) }
                                    shows = typed.map { it.copy(season = season.toIntOrNull() ?: it.season) }
                                    val first = shows.firstOrNull()
                                    if (first == null) status = "No show found. Try another name" else open(first)
                                }
                            },
                        ) { Text("Search") }
                        TextButton(onClick = onDismiss) { Text("Close") }
                    }
                }
                item {
                    Chips(shows, { it == show }, { if (it.isMovie) "${it.name} (film)" else it.name }) {
                        scope.launch { open(it) }
                    }
                    Chips(results.map { it.lang }.distinct(), { it == language }, ::languageName) { language = it }
                    if (status.isNotEmpty()) Text(status)
                }
                items(results.filter { it.lang == language }) { subtitle ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                status = "Downloading…"
                                scope.launch {
                                    runCatching { withIOContext { viewModel.useOnlineSubtitle(context, subtitle) } }
                                        .onSuccess {
                                            context.toast(it)
                                            onDismiss()
                                        }
                                        .onFailure { status = "Download failed: ${it.message}" }
                                }
                            }
                            .padding(vertical = MaterialTheme.padding.small),
                    ) {
                        Text(subtitle.release, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
    )
}

@Composable
private fun <T> Chips(values: List<T>, selected: (T) -> Boolean, label: (T) -> String, onClick: (T) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        values.forEach {
            FilterChip(selected = selected(it), onClick = { onClick(it) }, label = { Text(label(it)) })
        }
    }
}

private fun languageName(code: String): String =
    Locale.getISOLanguages().asSequence()
        .map { Locale(it) }
        .firstOrNull { runCatching { it.isO3Language }.getOrNull() == code }
        ?.getDisplayLanguage(Locale.getDefault())
        ?: code
