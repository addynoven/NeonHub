package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.FeedAddDialog
import eu.kanade.presentation.browse.FeedSource
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

private sealed interface AddStep {
    data object Kind : AddStep
    data object Extension : AddStep
    data class Listing(val source: FeedSource) : AddStep
    data object Feed : AddStep
}

private data class Choice(val label: String, val onClick: () -> Unit)

/** Add a row: an extension's Popular, Latest or saved search, or a row of the Feed. */
@Composable
fun AddHomeRowDialog(viewModel: NeonHomeViewModel, shown: Set<String>, onDismiss: () -> Unit) {
    var step by remember { mutableStateOf<AddStep>(AddStep.Kind) }
    val addRow: (HomeRowType, Long, Long?) -> Unit = { type, source, search ->
        viewModel.add(type, source, search)
        onDismiss()
    }

    when (val current = step) {
        AddStep.Kind -> {
            val choices = buildList {
                add(Choice(stringResource(TLMR.strings.home_add_extension)) { step = AddStep.Extension })
                add(Choice(stringResource(TLMR.strings.home_add_feed)) { step = AddStep.Feed })
                // The app's own rows, for bringing back ones that were removed
                if (HomeRowKeys.CONTINUE !in shown) {
                    add(Choice(stringResource(TLMR.strings.home_continue)) { addRow(HomeRowType.CONTINUE, 0, null) })
                }
                if (HomeRowKeys.BECAUSE !in shown) {
                    add(
                        Choice(stringResource(TLMR.strings.home_because_you_read, "…")) {
                            addRow(HomeRowType.BECAUSE, 0, null)
                        },
                    )
                }
            }
            ChoiceDialog(stringResource(TLMR.strings.home_add_row), choices, onDismiss)
        }

        AddStep.Extension -> {
            val sources by produceState<List<FeedSource>?>(null) { value = viewModel.addableSources() }
            sources?.let { list ->
                FeedAddDialog(
                    sources = list.toImmutableList(),
                    onDismiss = onDismiss,
                    onClickAdd = { source -> if (source != null) step = AddStep.Listing(source) else onDismiss() },
                    title = stringResource(TLMR.strings.home_add_row),
                )
            }
        }

        is AddStep.Listing -> {
            val source = current.source
            val searches by produceState(emptyList<SavedSearch>()) {
                value = viewModel.savedSearchesOf(source.id)
            }
            val choices = buildList {
                add(Choice(stringResource(MR.strings.popular)) { addRow(HomeRowType.POPULAR, source.id, null) })
                if (source.supportsLatest) {
                    add(Choice(stringResource(MR.strings.latest)) { addRow(HomeRowType.LATEST, source.id, null) })
                }
                searches.forEach { search ->
                    add(Choice(search.name) { addRow(HomeRowType.SEARCH, source.id, search.id) })
                }
            }
            ChoiceDialog(source.name, choices, onDismiss)
        }

        AddStep.Feed -> {
            val feeds by produceState(emptyList<HomeFeedChoice>()) { value = viewModel.feedChoices() }
            val choices = feeds.map { choice ->
                val latest = stringResource(MR.strings.latest)
                Choice("${choice.savedSearchName ?: latest} · ${choice.sourceName}") {
                    val search = choice.feed.savedSearch
                    addRow(if (search != null) HomeRowType.SEARCH else HomeRowType.LATEST, choice.feed.source, search)
                }
            }
            ChoiceDialog(stringResource(TLMR.strings.home_add_feed), choices, onDismiss)
        }
    }
}

@Composable
private fun ChoiceDialog(title: String, choices: List<Choice>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                choices.forEach { choice ->
                    Text(
                        text = choice.label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = choice.onClick)
                            .heightIn(min = 48.dp)
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}
