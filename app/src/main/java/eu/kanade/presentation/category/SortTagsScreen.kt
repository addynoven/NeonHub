package eu.kanade.presentation.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.category.genre.SortTagsViewModel
import eu.kanade.tachiyomi.util.system.toast
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

/** The tags the library can be sorted by, in order. Adapted from TachiyomiSY's SortTagScreen (via Komikku/Anikku). */
@Composable
fun SortTagsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = metroViewModel<SortTagsViewModel>()
    val loaded by viewModel.tags.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()

    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                navigateUp = navigator::pop,
                title = stringResource(TLMR.strings.sort_tags),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(lazyListState = lazyListState, onCreate = { creating = true })
        },
    ) { paddingValues ->
        val tags = loaded
        when {
            tags == null -> LoadingScreen(Modifier.padding(paddingValues))

            tags.isEmpty() -> EmptyScreen(
                stringRes = TLMR.strings.sort_tags_empty,
                modifier = Modifier.padding(paddingValues),
            )

            else -> LazyColumn(
                state = lazyListState,
                contentPadding = paddingValues + topSmallPaddingValues +
                    PaddingValues(horizontal = MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                itemsIndexed(tags, key = { _, tag -> tag }) { index, tag ->
                    ElevatedCard(modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = tag, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.move(tag, index - 1) }, enabled = index > 0) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = stringResource(TLMR.strings.action_move_up),
                                )
                            }
                            IconButton(onClick = { viewModel.move(tag, index + 1) }, enabled = index < tags.lastIndex) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDownward,
                                    contentDescription = stringResource(TLMR.strings.action_move_down),
                                )
                            }
                            IconButton(onClick = { deleting = tag }) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Delete,
                                    contentDescription = stringResource(MR.strings.action_delete),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        var name by rememberSaveable { mutableStateOf("") }
        val exists = stringResource(TLMR.strings.sort_tag_exists)
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text(text = stringResource(TLMR.strings.sort_tag_add)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(text = stringResource(TLMR.strings.sort_tag_name)) },
                )
            },
            dismissButton = {
                TextButton(onClick = { creating = false }) { Text(text = stringResource(MR.strings.action_cancel)) }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        if (viewModel.create(name)) creating = false else context.toast(exists)
                    },
                ) { Text(text = stringResource(MR.strings.action_ok)) }
            },
        )
    }

    deleting?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(text = stringResource(TLMR.strings.sort_tag_delete)) },
            text = { Text(text = tag) },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(text = stringResource(MR.strings.action_cancel)) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(tag)
                        deleting = null
                    },
                ) { Text(text = stringResource(MR.strings.action_ok)) }
            },
        )
    }
}
