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
import androidx.compose.runtime.collectAsState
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
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.library.isCountFinished
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.listimport.Hit
import eu.kanade.tachiyomi.data.track.listimport.ImportMessage
import eu.kanade.tachiyomi.data.track.listimport.ImportRow
import eu.kanade.tachiyomi.data.track.listimport.ImportSource
import eu.kanade.tachiyomi.data.track.listimport.ImportState
import eu.kanade.tachiyomi.data.track.listimport.ListImportSession
import eu.kanade.tachiyomi.data.track.listimport.ListStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Import an AniList or MyAnimeList list: choose sources, check the pairs, then add. */
@Composable
fun ListImportDialog(onDismiss: () -> Unit) {
    val state by ListImportSession.state.collectAsState()
    val close = {
        if (state.stage == ImportState.Stage.FINISHED) ListImportSession.reset()
        onDismiss()
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(MaterialTheme.padding.medium)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(TLMR.strings.list_import_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.stage != ImportState.Stage.SETUP) {
                        TextButton(onClick = ListImportSession::reset) {
                            Text(stringResource(TLMR.strings.list_import_start_over))
                        }
                    }
                    TextButton(onClick = close) { Text(stringResource(MR.strings.action_close)) }
                }
                state.message?.let { Text(it.text()) }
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
        Text(stringResource(TLMR.strings.list_import_sign_in))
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
            Chips(
                listOf(false, true),
                { it == anime },
                { stringResource(if (it) TLMR.strings.list_import_anime else TLMR.strings.list_import_manga) },
            ) { anime = it }
            Chips(ListStatus.entries, { it in statuses }, { it.label(anime) }) {
                statuses = if (it in statuses) statuses - it else statuses + it
            }
            Button(
                enabled = picked.isNotEmpty() && statuses.isNotEmpty(),
                onClick = {
                    val chosen = picked.mapNotNull { id -> sources.find { it.id == id } }
                    ListImportSession.match(graph, tracker, anime, statuses, chosen)
                },
            ) { Text(stringResource(TLMR.strings.list_import_find)) }
            Text(stringResource(TLMR.strings.list_import_pick_sources))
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

    if (running && isCountFinished(state.done, state.total)) {
        Text(stringResource(TLMR.strings.progress_finishing))
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    } else if (running) {
        Text(
            if (state.stage == ImportState.Stage.ADDING) {
                stringResource(TLMR.strings.list_import_adding, state.done, state.total)
            } else {
                stringResource(TLMR.strings.list_import_matched, state.done, state.total)
            },
        )
        LinearProgressIndicator(
            progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        if (state.stage == ImportState.Stage.MATCHING) {
            TextButton(onClick = ListImportSession::stop) { Text(stringResource(TLMR.strings.list_import_stop)) }
        }
        if (state.stage == ImportState.Stage.REVIEW) {
            Button(enabled = ticked > 0, onClick = ListImportSession::add) {
                Text(stringResource(TLMR.strings.list_import_add, ticked))
            }
        }
    }
    if (state.stage == ImportState.Stage.REVIEW && state.rows.isEmpty()) {
        Text(stringResource(TLMR.strings.list_import_nothing_new))
    }

    // Found pairs first, so what needs checking is at the top and misses are together at the end
    val rows = state.rows.sortedBy {
        if (it.chosen != null) {
            0
        } else if (it.searched) {
            2
        } else {
            1
        }
    }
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
                    row.searched -> stringResource(TLMR.strings.list_import_no_match)
                    else -> stringResource(TLMR.strings.list_import_waiting)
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
    var status by remember { mutableStateOf<StringResource?>(null) }
    fun pick(hit: Hit) {
        ListImportSession.choose(row.entry.remoteId, hit)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_close)) } },
        title = { Text(row.entry.title) },
        text = {
            LazyColumn {
                item {
                    OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true)
                    TextButton(
                        onClick = {
                            status = TLMR.strings.list_import_searching
                            scope.launch {
                                hits = withContext(Dispatchers.IO) {
                                    ListImportSession.sources.flatMap { ListImportSession.query(it, query) }
                                }
                                status = TLMR.strings.list_import_nothing_found.takeIf { hits.isEmpty() }
                            }
                        },
                    ) { Text(stringResource(MR.strings.action_search)) }
                    status?.let { Text(stringResource(it)) }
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
private fun <T> Chips(
    values: List<T>,
    selected: (T) -> Boolean,
    label: @Composable (T) -> String,
    onClick: (T) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        values.forEach {
            FilterChip(selected = selected(it), onClick = { onClick(it) }, label = { Text(label(it)) })
        }
    }
}

@Composable
private fun ImportMessage.text(): String = when (this) {
    is ImportMessage.Reading -> stringResource(TLMR.strings.list_import_reading_list, tracker)

    is ImportMessage.AlreadyInLibrary -> stringResource(TLMR.strings.list_import_already_in_library, count)

    is ImportMessage.ReadFailed -> stringResource(TLMR.strings.list_import_read_failed, reason)

    is ImportMessage.Added -> if (failed.isEmpty()) {
        stringResource(TLMR.strings.list_import_added, count)
    } else {
        stringResource(
            TLMR.strings.list_import_added_with_failures,
            count,
            failed.joinToString(),
        )
    }
}

@Composable
private fun ListStatus.label(anime: Boolean) = stringResource(
    when (this) {
        ListStatus.CURRENT -> if (anime) TLMR.strings.list_import_watching else TLMR.strings.list_import_reading
        ListStatus.PLANNING -> TLMR.strings.list_import_planning
        ListStatus.COMPLETED -> TLMR.strings.list_import_completed
        ListStatus.PAUSED -> TLMR.strings.list_import_paused
        ListStatus.DROPPED -> TLMR.strings.list_import_dropped
        ListStatus.REPEATING -> if (anime) TLMR.strings.list_import_rewatching else TLMR.strings.list_import_rereading
    },
)
