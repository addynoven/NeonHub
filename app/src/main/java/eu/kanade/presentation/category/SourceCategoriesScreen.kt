package eu.kanade.presentation.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.category.components.CategoryRenameDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.category.sources.SourceCategoriesViewModel
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Edit
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

/** Where the user makes, renames and deletes the groups of their source lists. */
@Composable
fun SourceCategoriesScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<SourceCategoriesViewModel>()
    val loaded by viewModel.categories.collectAsStateWithLifecycle()
    val categories = loaded.orEmpty()
    val lazyListState = rememberLazyListState()

    var creating by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                navigateUp = navigator::pop,
                title = stringResource(TLMR.strings.source_categories),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(lazyListState = lazyListState, onCreate = { creating = true })
        },
    ) { paddingValues ->
        when {
            loaded == null -> LoadingScreen(Modifier.padding(paddingValues))

            categories.isEmpty() -> EmptyScreen(
                stringRes = TLMR.strings.source_categories_empty,
                modifier = Modifier.padding(paddingValues),
            )

            else -> LazyColumn(
                state = lazyListState,
                contentPadding = paddingValues + topSmallPaddingValues +
                    PaddingValues(horizontal = MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                items(categories, key = { it }) { category ->
                    SourceCategoryItem(
                        category = category,
                        onRename = { renaming = category },
                        onDelete = { deleting = category },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (creating) {
        CategoryCreateDialog(
            onDismissRequest = { creating = false },
            onCreate = viewModel::create,
            categories = categories,
        )
    }
    renaming?.let { category ->
        CategoryRenameDialog(
            onDismissRequest = { renaming = null },
            onRename = { viewModel.rename(category, it) },
            categories = categories,
            category = category,
        )
    }
    deleting?.let { category ->
        CategoryDeleteDialog(
            onDismissRequest = { deleting = null },
            onDelete = { viewModel.delete(category) },
            category = category,
        )
    }
}

@Composable
private fun SourceCategoryItem(
    category: String,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRename)
                .padding(vertical = MaterialTheme.padding.small)
                .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = category, modifier = Modifier.weight(1f))
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Edit,
                    contentDescription = stringResource(MR.strings.action_rename_category),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Delete,
                    contentDescription = stringResource(MR.strings.action_delete),
                )
            }
        }
    }
}

/** Picks the groups one source is in, with a way to the screen that makes them. */
@Composable
fun SourceCategoryPickerDialog(
    sourceName: String,
    selected: Set<String>,
    categories: List<String>,
    onConfirm: (Set<String>) -> Unit,
    onEditCategories: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    var picked by remember { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = sourceName) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (categories.isEmpty()) Text(text = stringResource(TLMR.strings.source_categories_empty))
                categories.forEach { category ->
                    LabeledCheckbox(
                        label = category,
                        checked = category in picked,
                        onCheckedChange = { picked = if (it) picked + category else picked - category },
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onEditCategories) {
                Text(text = stringResource(MR.strings.action_edit_categories))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picked) }) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}
