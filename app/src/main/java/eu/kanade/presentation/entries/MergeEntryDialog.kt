package eu.kanade.presentation.entries

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.library.MergedChapters
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import eu.kanade.tachiyomi.data.library.MergedSourceSettings
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MergeEntryDialog(
    entryId: Long,
    isManga: Boolean,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val merges by remember { MergedEntryStore.mergesFlow(context) }.collectAsState()
    val mergedIds = remember(merges, entryId, isManga) {
        merges[MergedEntryStore.key(isManga, entryId)].orEmpty().toSet()
    }

    val allEntries: List<Pair<Long, String>> = if (isManga) {
        val list by remember { context.appGraph.getLibraryManga.subscribe() }.collectAsState(emptyList())
        remember(list) {
            list.distinctBy { it.manga.id }.map { it.manga.id to it.manga.title }
        }
    } else {
        val list by remember { context.appGraph.getLibraryAnime.subscribe() }.collectAsState(emptyList())
        remember(list) {
            list.distinctBy { it.anime.id }.map { it.anime.id to it.anime.title }
        }
    }

    var query by remember { mutableStateOf("") }
    // KMK --> listed in priority order, with the way duplicates are removed
    // A merged entry can be outside the library, so its title is read on its own
    val mergedEntries by produceState(emptyList<Pair<Long, String>>(), allEntries, mergedIds) {
        val byId = allEntries.toMap()
        value = mergedIds.mapNotNull { id ->
            val title = byId[id] ?: if (isManga) {
                context.appGraph.getManga.await(id)?.title
            } else {
                context.appGraph.getAnime.await(id)?.title
            }
            title?.let { id to it }
        }
    }
    val sourceFlags by remember { MergedSourceSettings.flowOf(context) }.collectAsState()
    val modes by MergedEntryStore.modes.collectAsState()
    val mode = modes[MergedEntryStore.key(isManga, entryId)] ?: MergedChapters.DEDUPE_PRIORITY
    // KMK <--
    val candidates = remember(allEntries, mergedIds, entryId, query) {
        allEntries
            .filter { it.first != entryId && it.first !in mergedIds }
            .filter { query.isBlank() || it.second.contains(query, ignoreCase = true) }
            .take(50)
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TLMR.strings.action_merge)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(TLMR.strings.merge_entries_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    if (mergedEntries.isNotEmpty()) {
                        items(mergedEntries, key = { "merged_${it.first}" }) { (id, title) ->
                            // KMK -->
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // KMK -->
                                    IconButton(
                                        onClick = { MergedEntryStore.moveUp(context, isManga, entryId, id) },
                                        enabled = id != mergedEntries.first().first,
                                    ) {
                                        Icon(
                                            Icons.Outlined.ArrowUpward,
                                            contentDescription = stringResource(TLMR.strings.merge_move_up),
                                        )
                                    }
                                    // KMK <--
                                    IconButton(
                                        onClick = {
                                            MergedEntryStore.removeMerge(context, isManga, entryId, id)
                                        },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(MR.strings.action_remove),
                                        )
                                    }
                                }
                                val flags = sourceFlags[MergedSourceSettings.key(isManga, entryId, id)] ?: 0
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        MergedSourceSettings.NO_UPDATES to TLMR.strings.merge_source_updates,
                                        MergedSourceSettings.NO_DOWNLOADS to TLMR.strings.merge_source_downloads,
                                    ).forEach { (flag, label) ->
                                        FilterChip(
                                            selected = flags and flag == 0,
                                            onClick = {
                                                MergedSourceSettings.toggle(context, isManga, entryId, id, flag)
                                            },
                                            label = { Text(stringResource(label)) },
                                        )
                                    }
                                }
                            }
                            // KMK <--
                        }
                        // KMK -->
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    MergedChapters.DEDUPE_PRIORITY to TLMR.strings.merge_dedupe_priority,
                                    MergedChapters.DEDUPE_NONE to TLMR.strings.merge_dedupe_none,
                                    MergedChapters.DEDUPE_MOST_ITEMS to TLMR.strings.merge_dedupe_most,
                                    MergedChapters.DEDUPE_HIGHEST_NUMBER to TLMR.strings.merge_dedupe_highest,
                                ).forEach { (value, label) ->
                                    FilterChip(
                                        selected = mode == value,
                                        onClick = {
                                            MergedEntryStore.setDedupeMode(context, isManga, entryId, value)
                                        },
                                        label = { Text(stringResource(label)) },
                                    )
                                }
                            }
                        }
                        // KMK <--
                        item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                    items(candidates, key = { "cand_${it.first}" }) { (id, title) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    MergedEntryStore.addMerge(context, isManga, entryId, id)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(Icons.Outlined.Add, contentDescription = null)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
    )
}
