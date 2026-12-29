package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import mihon.core.navigation.LocalNavigator
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun EditHomeScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<NeonHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val showAdult by viewModel.showAdult.collectAsState()

    val forYou = metroViewModel<ForYouViewModel>()
    val forYouOn by forYou.enabled.collectAsState()
    val hasHidden by forYou.hasHidden.collectAsStateWithLifecycle(initialValue = false)
    LaunchedEffect(Unit) { viewModel.loadEdit() }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TLMR.strings.home_edit),
                navigateUp = { navigator.pop() },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val stored = state.editRows.orEmpty()
        val rows = remember { mutableStateListOf<HomeEditRow>() }
        val listState = rememberLazyListState()
        val reorderable = rememberReorderableLazyListState(listState, contentPadding) { from, to ->
            val fromIndex = rows.indexOfFirst { it.spec.key == from.key }
            val toIndex = rows.indexOfFirst { it.spec.key == to.key }
            if (fromIndex >= 0 && toIndex >= 0) rows.add(toIndex, rows.removeAt(fromIndex))
        }
        LaunchedEffect(stored) {
            if (!reorderable.isAnyItemDragging) {
                rows.clear()
                rows.addAll(stored)
            }
        }

        LazyColumn(state = listState, contentPadding = contentPadding) {
            item(key = "adult") {
                SwitchPreferenceWidget(
                    title = stringResource(TLMR.strings.pref_home_show_adult),
                    checked = showAdult,
                    onCheckedChanged = viewModel.showAdult::set,
                )
            }
            item(key = "for-you") {
                SwitchPreferenceWidget(
                    title = stringResource(TLMR.strings.home_for_you),
                    subtitle = stringResource(TLMR.strings.home_for_you_from),
                    checked = forYouOn,
                    onCheckedChanged = forYou.enabled::set,
                )
            }
            if (hasHidden) {
                item(key = "for-you-hidden") {
                    TextButton(
                        onClick = forYou::showHidden,
                        modifier = Modifier
                            .padding(horizontal = MaterialTheme.padding.small)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(TLMR.strings.home_for_you_show_hidden))
                    }
                }
            }
            item(key = "header-rows") { SectionHeader(stringResource(TLMR.strings.home_your_rows)) }
            items(rows, key = { it.spec.key }) { row ->
                ReorderableItem(reorderable, row.spec.key) {
                    val (title, subtitle) = editRowText(row)
                    Surface {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = stringResource(TLMR.strings.home_reorder_row, title),
                                modifier = Modifier
                                    .draggableHandle(onDragStopped = { viewModel.reorder(rows.toList()) })
                                    .size(48.dp)
                                    .padding(12.dp),
                            )
                            RowText(title, subtitle, Modifier.weight(1f))
                            IconButton(onClick = { viewModel.remove(row) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(TLMR.strings.home_remove_row, title),
                                )
                            }
                        }
                    }
                }
            }
            item(key = "add") {
                OutlinedButton(
                    onClick = { adding = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MaterialTheme.padding.medium)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(stringResource(TLMR.strings.home_add_row))
                }
            }
            // Each title's "because you read" row can go on its own; the kind as a whole is one of the rows above
            val because = state.content?.rows.orEmpty().filter { it.spec.type == HomeRowType.BECAUSE }
            if (because.isNotEmpty() && rows.any { it.spec.key == HomeRowKeys.BECAUSE }) {
                item(key = "header-because") { SectionHeader(stringResource(TLMR.strings.home_because_rows)) }
                items(because, key = { "shown-" + it.spec.key }) { row ->
                    val title = homeRowTitle(row).first
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(start = MaterialTheme.padding.medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RowText(title, "", Modifier.weight(1f))
                        IconButton(onClick = { viewModel.hide(row) }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(TLMR.strings.home_remove_row, title),
                            )
                        }
                    }
                }
            }
            if (state.suggestions.isNotEmpty()) {
                item(key = "header-suggested") { SectionHeader(stringResource(TLMR.strings.home_suggested)) }
                items(state.suggestions, key = { "suggest-" + it.spec.key }) { suggestion ->
                    SuggestionRow(
                        suggestion = suggestion,
                        onAdd = { viewModel.accept(suggestion) },
                        onDismiss = { viewModel.dismiss(suggestion) },
                    )
                }
            }
        }
    }

    if (adding) {
        AddHomeRowDialog(
            viewModel = viewModel,
            shown = state.editRows.orEmpty().mapTo(HashSet()) { it.spec.key },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)
            .semantics { heading() },
    )
}

@Composable
private fun RowText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun editRowText(row: HomeEditRow): Pair<String, String> = when (row.spec.type) {
    HomeRowType.CONTINUE -> stringResource(TLMR.strings.home_continue) to
        stringResource(TLMR.strings.home_continue_summary)

    HomeRowType.BECAUSE -> stringResource(TLMR.strings.home_because_you_read_or_watched) to
        stringResource(TLMR.strings.home_because_summary)

    HomeRowType.POPULAR -> stringResource(MR.strings.popular) to row.sourceName

    HomeRowType.LATEST -> stringResource(MR.strings.latest) to row.sourceName

    HomeRowType.SEARCH -> row.savedSearchName.orEmpty() to
        stringResource(TLMR.strings.home_your_filter, row.sourceName)

    // FOR_YOU rows are not listed here: the order leaves them out
    HomeRowType.AUTHOR, HomeRowType.PINNED_AUTHOR, HomeRowType.TAG, HomeRowType.FOR_YOU ->
        stringResource(TLMR.strings.home_more_by, row.spec.person.orEmpty()) to row.sourceName
}

@Composable
private fun SuggestionRow(suggestion: HomeSuggestion, onAdd: () -> Unit, onDismiss: () -> Unit) {
    val (title, subtitle) = when (suggestion) {
        is HomeSuggestion.Tag ->
            suggestion.tag to
                stringResource(TLMR.strings.home_suggest_tag_summary, suggestion.sourceName)

        is HomeSuggestion.Author -> stringResource(TLMR.strings.home_suggest_author, suggestion.name) to
            stringResource(
                TLMR.strings.home_suggest_author_summary,
                suggestion.sourceName,
                suggestion.titleCount.toString(),
            )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        FilledTonalButton(onClick = onAdd) { Text(stringResource(MR.strings.action_add)) }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(TLMR.strings.home_dismiss, title),
            )
        }
    }
}
