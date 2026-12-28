package eu.kanade.presentation.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.category.biometric.LockTimesViewModel
import eu.kanade.tachiyomi.ui.category.biometric.TimeRange
import eu.kanade.tachiyomi.ui.category.biometric.TimeRangeItem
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** The times of day the app lock applies to. Adapted from TachiyomiSY's BiometricTimesScreen (via Anikku). */
@Composable
fun LockTimesScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = metroViewModel<LockTimesViewModel>()
    val loaded by viewModel.timeRanges.collectAsStateWithLifecycle()
    val conflict by viewModel.conflict.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()

    // null: no dialog; otherwise the start time already picked (or ZERO while picking it)
    var picking by remember { mutableStateOf<Duration?>(null) }
    var pickingStart by remember { mutableStateOf(true) }
    var deleting by remember { mutableStateOf<TimeRangeItem?>(null) }

    val conflictMessage = stringResource(TLMR.strings.lock_time_conflicts)
    LaunchedEffect(conflict) {
        if (conflict) {
            context.toast(conflictMessage)
            viewModel.conflict.value = false
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                navigateUp = navigator::pop,
                title = stringResource(TLMR.strings.lock_times),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(
                lazyListState = lazyListState,
                onCreate = {
                    pickingStart = true
                    picking = Duration.ZERO
                },
            )
        },
    ) { paddingValues ->
        val items = loaded
        when {
            items == null -> LoadingScreen(Modifier.padding(paddingValues))

            items.isEmpty() -> EmptyScreen(
                stringRes = TLMR.strings.lock_times_empty,
                modifier = Modifier.padding(paddingValues),
            )

            else -> LazyColumn(
                state = lazyListState,
                contentPadding = paddingValues + topSmallPaddingValues +
                    PaddingValues(horizontal = MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                items(items, key = { it.timeRange.toPreferenceString() }) { item ->
                    ElevatedCard(modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = item.formattedString, modifier = Modifier.weight(1f))
                            IconButton(onClick = { deleting = item }) {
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

    picking?.let { start ->
        TimePickerDialog(
            title = stringResource(if (pickingStart) TLMR.strings.lock_time_start else TLMR.strings.lock_time_end),
            onDismissRequest = { picking = null },
            onConfirm = { picked ->
                if (pickingStart) {
                    pickingStart = false
                    picking = picked
                } else {
                    picking = null
                    viewModel.create(TimeRange(start, picked))
                }
            },
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(text = stringResource(TLMR.strings.lock_time_delete)) },
            text = { Text(text = stringResource(TLMR.strings.lock_time_delete_confirmation, item.formattedString)) },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(text = stringResource(MR.strings.action_cancel)) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(item)
                        deleting = null
                    },
                ) { Text(text = stringResource(MR.strings.action_ok)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onConfirm: (Duration) -> Unit,
) {
    // Keyed by the title so the end picker does not start as the start picker was left
    val state = key(title) {
        rememberTimePickerState(is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        text = { TimePicker(state = state) },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(text = stringResource(MR.strings.action_cancel)) }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour.hours + state.minute.minutes) }) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}
