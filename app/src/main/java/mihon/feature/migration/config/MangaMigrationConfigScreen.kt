package mihon.feature.migration.config

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Deselect
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.manga.components.MangaSourceIcon
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import mihon.app.di.appGraph
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaMigrationListRoute
import mihon.core.navigation.MigrateMangaSearchRoute
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.manga.model.Source
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.shouldExpandFAB

@Composable
fun MangaMigrationConfigScreen(mangaIds: Collection<Long>) {
    val navigator = LocalNavigator.current

    val screenModel = metroViewModel<MangaMigrationConfigViewModel>()
    val state by screenModel.state.collectAsState()

    var migrationSheetOpen by rememberSaveable { mutableStateOf(false) }

    // KMK -->
    val context = LocalContext.current
    val sourcePreferences = remember(context) { context.appGraph.sourcePreferences }
    // KMK <--

    // KMK -->
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = searchQuery != null) { searchQuery = null }
    // KMK <--

    fun continueMigration(openSheet: Boolean, extraSearchQuery: String?) {
        val mangaId = mangaIds.singleOrNull()
        // KMK -->
        // The sheet opens for a single entry too: that is where smart search is turned on.
        if (openSheet) {
            // KMK <--
            migrationSheetOpen = true
            return
        }
        // KMK -->
        val route = if (mangaId == null || sourcePreferences.migrationSmartSearchSingleEntry.get()) {
            // KMK <--
            MangaMigrationListRoute(mangaIds, extraSearchQuery)
        } else {
            MigrateMangaSearchRoute(mangaId)
        }
        navigator.replace(route)
    }

    if (state.isLoading) {
        LoadingScreen()
        return
    }

    Scaffold(
        topBar = { scrollBehavior ->
            // KMK -->
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.migrationConfigScreen_selectedHeader)) },
                searchQuery = searchQuery,
                onChangeSearchQuery = { searchQuery = it },
                // KMK <--
                navigateUp = navigator::pop,
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.migrationConfigScreen_selectEnabledLabel),
                                icon = Icons.Outlined.SelectAll,
                                onClick = { screenModel.selectAllEnabled() },
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.migrationConfigScreen_selectPinnedLabel),
                                icon = Icons.Outlined.SelectAll,
                                onClick = { screenModel.selectAllPinned() },
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.migrationConfigScreen_selectNoneLabel),
                                icon = Icons.Outlined.Deselect,
                                onClick = { screenModel.unselectAll() },
                            ),
                            // KMK -->
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.migrationConfigScreen_selectAllLabel),
                                onClick = { screenModel.selectAll() },
                            ),
                            // KMK <--
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            val lazyListState = rememberLazyListState()
            SmallExtendedFloatingActionButton(
                text = { Text(text = stringResource(MR.strings.migrationConfigScreen_continueButtonText)) },
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                    )
                },
                onClick = { continueMigration(true, null) },
                expanded = lazyListState.shouldExpandFAB(),
            )
        },
    ) { contentPadding ->
        val lazyListState = rememberLazyListState()
        // KMK -->
        val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
            val fromId = from.key as? Long ?: return@rememberReorderableLazyListState
            val toId = to.key as? Long ?: return@rememberReorderableLazyListState
            screenModel.reorderSources(fromId, toId)
        }
        val (selected, available) = migrationSourceSections(
            sources = state.sources,
            includedIds = state.includedSourceIds,
            query = searchQuery.orEmpty(),
            id = { it.id },
            name = { it.name },
        )

        FastScrollLazyColumn(
            state = lazyListState,
            contentPadding = contentPadding,
        ) {
            listOf(
                MR.strings.migrationConfigScreen_selectedHeader to selected,
                MR.strings.migrationConfigScreen_availableHeader to available,
            ).forEachIndexed { section, (header, sources) ->
                if (sources.isEmpty()) return@forEachIndexed
                item(key = "header-$section") {
                    Text(
                        text = stringResource(header),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .animateItem()
                            .padding(MaterialTheme.padding.medium),
                    )
                }
                items(
                    items = sources,
                    key = { it.id },
                ) { source ->
                    val isSelected = source.id in state.includedSourceIds
                    ReorderableItem(reorderableState, key = source.id, enabled = isSelected) { isDragging ->
                        val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp)
                        ElevatedCard(
                            shape = RoundedCornerShape(0.dp),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = elevation),
                        ) {
                            MigrationSourceItem(
                                source = source,
                                isSelected = isSelected,
                                onSelect = { screenModel.toggleSource(source.id) },
                            )
                        }
                    }
                }
            }
        }
        // KMK <--
    }

    if (migrationSheetOpen) {
        MangaMigrationConfigScreenSheet(
            onDismissRequest = { migrationSheetOpen = false },
            onStartMigration = { extraSearchQuery ->
                migrationSheetOpen = false
                continueMigration(false, extraSearchQuery)
            },
            // KMK -->
            isSingleEntry = mangaIds.size == 1,
            // KMK <--
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MangaMigrationConfigViewModel(
    private val sourceManager: MangaSourceManager,
    private val sourcePreferences: SourcePreferences,
) : ViewModel() {

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    init {
        viewModelScope.launchIO {
            initSources()
        }
    }

    private suspend fun initSources() {
        val languages = sourcePreferences.enabledLanguages.get()
        val pinnedSources = sourcePreferences.pinnedMangaSources.get().mapNotNull { it.toLongOrNull() }
        val includedSources = sourcePreferences.migrationMangaSources.get()
        val sources = sourceManager.getCatalogueSources()
            .filterIsInstance<HttpSource>()
            .filter { it.lang in languages }
            .sortedWith(
                compareByDescending<HttpSource> { it.id in includedSources }
                    .thenByDescending { it.id in pinnedSources }
                    .thenBy { it.name }
                    .thenBy { it.lang },
            )
            .map { it.toDomainSource() }

        mutableState.update {
            it.copy(
                sources = sources,
                includedSourceIds = includedSources,
            )
        }
    }

    fun toggleSource(sourceId: Long) {
        mutableState.update { state ->
            val includedSourceIds = if (sourceId in state.includedSourceIds) {
                state.includedSourceIds - sourceId
            } else {
                state.includedSourceIds + sourceId
            }
            sourcePreferences.migrationMangaSources.set(includedSourceIds)
            state.copy(includedSourceIds = includedSourceIds)
        }
    }

    fun selectAllEnabled() {
        viewModelScope.launchIO {
            val languages = sourcePreferences.enabledLanguages.get()
            val disabledSources = sourcePreferences.disabledMangaSources.get()
                .mapNotNull { it.toLongOrNull() }
            val enabledSourceIds = sourceManager.getCatalogueSources()
                .filterIsInstance<HttpSource>()
                .filter { it.lang in languages && it.id !in disabledSources }
                .map { it.id }

            mutableState.update { state ->
                val includedSourceIds = (state.includedSourceIds + enabledSourceIds).distinct()
                sourcePreferences.migrationMangaSources.set(includedSourceIds)
                state.copy(includedSourceIds = includedSourceIds)
            }
        }
    }

    fun selectAllPinned() {
        val pinnedSources = sourcePreferences.pinnedMangaSources.get().mapNotNull { it.toLongOrNull() }
        mutableState.update { state ->
            val includedSourceIds = (state.includedSourceIds + pinnedSources).distinct()
            sourcePreferences.migrationMangaSources.set(includedSourceIds)
            state.copy(includedSourceIds = includedSourceIds)
        }
    }

    fun unselectAll() {
        mutableState.update { state ->
            sourcePreferences.migrationMangaSources.set(emptyList())
            state.copy(includedSourceIds = emptyList())
        }
    }

    // KMK -->
    fun selectAll() {
        mutableState.update { state ->
            val includedSourceIds = (state.includedSourceIds + state.sources.map { it.id }).distinct()
            sourcePreferences.migrationMangaSources.set(includedSourceIds)
            state.copy(includedSourceIds = includedSourceIds)
        }
    }

    fun reorderSources(fromId: Long, toId: Long) {
        mutableState.update { state ->
            val includedSourceIds = moveMigrationSource(state.includedSourceIds, fromId, toId)
            sourcePreferences.migrationMangaSources.set(includedSourceIds)
            state.copy(includedSourceIds = includedSourceIds)
        }
    }
    // KMK <--

    data class State(
        val isLoading: Boolean = false,
        val sources: List<Source> = emptyList(),
        val includedSourceIds: List<Long> = emptyList(),
    )
}

@Composable
private fun ReorderableCollectionItemScope.MigrationSourceItem(
    source: Source,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onSelect),
        supportingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            ) {
                Text(
                    text = LocaleHelper.getDisplayName(source.lang),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (source.isStub) {
                    Pill(
                        text = stringResource(MR.strings.not_installed),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null,
                )
                MangaSourceIcon(source = source)
            }
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            ) {
                val icon = if (isSelected) Icons.Outlined.Deselect else Icons.Outlined.SelectAll
                Icon(
                    imageVector = Icons.Outlined.DragHandle,
                    contentDescription = null,
                    modifier = Modifier.draggableHandle(),
                )
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        ),
        content = {
            Text(
                text = source.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

private fun HttpSource.toDomainSource(): Source {
    return Source(
        id = id,
        lang = lang,
        name = name,
        supportsLatest = supportsLatest,
        isStub = false,
    )
}
