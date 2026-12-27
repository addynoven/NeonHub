package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.listimport.Hit
import eu.kanade.tachiyomi.data.track.listimport.ImportRow
import eu.kanade.tachiyomi.data.track.listimport.ImportSource
import eu.kanade.tachiyomi.data.track.listimport.ImportState
import eu.kanade.tachiyomi.data.track.listimport.ListImportSession
import eu.kanade.tachiyomi.data.track.listimport.ListStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import tachiyomi.presentation.core.components.material.padding
import androidx.compose.runtime.collectAsState

/** Import an AniList or MyAnimeList list: choose sources, check the pairs, then add. */
@Composable
fun ListImportDialog(onDismiss: () -> Unit) {
    val state by ListImportSession.state.collectAsState()
    val close = {
        if (state.stage == ImportState.Stage.FINISHED) ListImportSession.reset()
        onDismiss()
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(MaterialTheme.padding.medium)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Import your list", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (state.stage != ImportState.Stage.SETUP) {
                        TextButton(onClick = ListImportSession::reset) { Text("Start over") }
                    }
                    TextButton(onClick = close) { Text("Close") }
                }
                if (state.message.isNotEmpty()) Text(state.message)
                when (state.stage) {
                    ImportState.Stage.SETUP -> Setup()
                    else -> Review(state)
                }
            }
        }
    }
}

@Composable
private fun Setup() {
    val context = LocalContext.current
    val graph = remember { context.appGraph }
    val trackers = remember {
        listOf<Tracker>(graph.trackerManager.aniList, graph.trackerManager.myAnimeList).filter { it.isLoggedIn }
    }
    if (trackers.isEmpty()) {
        Text("Sign in to AniList or MyAnimeList first, on the Tracking page.")
        return
    }
    var tracker by remember { mutableStateOf(trackers.first()) }
    var anime by remember { mutableStateOf(false) }
    var statuses by remember { mutableStateOf(setOf(ListStatus.CURRENT)) }
    var sources by remember { mutableStateOf(emptyList<ImportSource>()) }
    var picked by remember { mutableStateOf(emptyList<Long>()) }
    LaunchedEffect(anime) {
        picked = emptyList()
        sources = withContext(Dispatchers.IO) { ListImportSession.availableSources(graph, anime) }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        item {
            Chips(trackers, { it == tracker }, { it.name }) { tracker = it }
            Chips(listOf(false, true), { it == anime }, { if (it) "Anime" else "Manga" }) { anime = it }
            Chips(ListStatus.entries, { it in statuses }, { it.label(anime) }) {
                statuses = if (it in statuses) statuses - it else statuses + it
            }
            Button(
                enabled = picked.isNotEmpty() && statuses.isNotEmpty(),
                onClick = {
                    val chosen = picked.mapNotNull { id -> sources.find { it.id == id } }
                    ListImportSession.match(graph, tracker, anime, statuses, chosen)
                },
            ) { Text("Find titles") }
            Text("Tick your sources in the order to try them")
        }
        items(sources, key = { it.id }) { source ->
            val order = picked.indexOf(source.id)
            val toggle = { picked = if (order >= 0) picked - source.id else picked + source.id }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable(onClick = toggle),
            ) {
                Checkbox(checked = order >= 0, onCheckedChange = { toggle() })
                Text(if (order >= 0) "${order + 1}. ${source.name}" else source.name)
            }
        }
    }
}

@Composable
private fun Review(state: ImportState) {
    var editing by remember { mutableStateOf<Long?>(null) }
    val running = state.stage == ImportState.Stage.MATCHING || state.stage == ImportState.Stage.ADDING
    val ticked = state.rows.count { it.ticked }

    if (running) {
        Text(
            if (state.stage == ImportState.Stage.ADDING) {
                "Adding ${state.done} of ${state.total}"
            } else {
                "Matched ${state.done} of ${state.total}"
            },
        )
        LinearProgressIndicator(
            progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        if (state.stage == ImportState.Stage.MATCHING) {
            TextButton(onClick = ListImportSession::stop) { Text("Stop searching") }
        }
        if (state.stage == ImportState.Stage.REVIEW) {
            Button(enabled = ticked > 0, onClick = ListImportSession::add) { Text("Add $ticked to library") }
        }
    }
    if (state.stage == ImportState.Stage.REVIEW && state.rows.isEmpty()) Text("Nothing new to import")

    // Found pairs first, so what needs checking is at the top and misses are together at the end
    val rows = state.rows.sortedBy { if (it.chosen != null) 0 else if (it.searched) 2 else 1 }
    LazyColumn {
        items(rows, key = { it.entry.remoteId }) { row ->
            PairRow(row, enabled = state.stage == ImportState.Stage.REVIEW) { editing = row.entry.remoteId }
        }
    }

    state.rows.find { it.entry.remoteId == editing }?.let { row -> ChangeMatch(row) { editing = null } }
}

@Composable
private fun PairRow(row: ImportRow, enabled: Boolean, onChange: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onChange),
    ) {
        Checkbox(
            checked = row.ticked,
            enabled = enabled && row.chosen != null,
            onCheckedChange = { ListImportSession.tick(row.entry.remoteId, it) },
        )
        Column(Modifier.padding(vertical = MaterialTheme.padding.extraSmall)) {
            Text(row.entry.title, style = MaterialTheme.typography.bodyLarge)
            val chosen = row.chosen
            Text(
                text = when {
                    chosen != null -> "→ ${chosen.title} · ${chosen.sourceName}"
                    row.searched -> "No match. Tap to search"
                    else -> "Waiting…"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (chosen != null && !row.ticked) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

/** Other candidates for one title, plus a search by hand in the chosen sources. */
@Composable
private fun ChangeMatch(row: ImportRow, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(row.entry.title) }
    var hits by remember { mutableStateOf(row.matches.map { it.hit }) }
    var status by remember { mutableStateOf("") }
    fun pick(hit: Hit) {
        ListImportSession.choose(row.entry.remoteId, hit)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(row.entry.title) },
        text = {
            LazyColumn {
                item {
                    OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true)
                    TextButton(
                        onClick = {
                            status = "Searching…"
                            scope.launch {
                                hits = withContext(Dispatchers.IO) {
                                    ListImportSession.sources.flatMap { ListImportSession.query(it, query) }
                                }
                                status = if (hits.isEmpty()) "Nothing found" else ""
                            }
                        },
                    ) { Text("Search") }
                    if (status.isNotEmpty()) Text(status)
                }
                items(hits) { hit ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { pick(hit) }
                            .padding(vertical = MaterialTheme.padding.small),
                    ) {
                        Text(hit.title)
                        Text(hit.sourceName, style = MaterialTheme.typography.bodySmall)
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

private fun ListStatus.label(anime: Boolean) = when (this) {
    ListStatus.CURRENT -> if (anime) "Watching" else "Reading"
    ListStatus.PLANNING -> "Planning"
    ListStatus.COMPLETED -> "Completed"
    ListStatus.PAUSED -> "Paused"
    ListStatus.DROPPED -> "Dropped"
    ListStatus.REPEATING -> if (anime) "Rewatching" else "Rereading"
}
