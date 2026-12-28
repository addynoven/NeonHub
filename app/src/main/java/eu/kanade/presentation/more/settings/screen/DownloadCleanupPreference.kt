package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hippo.unifile.UniFile
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.util.system.toast
import mihon.app.di.appGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource

/** The "clean up downloads" setting: pick what to remove, see how much that is, and confirm before it goes. */
@Composable
fun downloadCleanupPreference(): Preference.PreferenceItem.TextPreference {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cleaner = remember { context.appGraph.downloadCleaner }
    var choosing by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<UniFile>?>(null) }
    var removeRead by remember { mutableStateOf(false) }
    var removeNotInLibrary by remember { mutableStateOf(false) }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(TLMR.strings.pref_clean_downloads)) },
            text = {
                Column {
                    LabeledCheckbox(
                        label = stringResource(TLMR.strings.clean_downloads_orphaned),
                        checked = true,
                        onCheckedChange = {},
                        enabled = false,
                    )
                    LabeledCheckbox(
                        label = stringResource(TLMR.strings.clean_downloads_read),
                        checked = removeRead,
                        onCheckedChange = { removeRead = it },
                    )
                    LabeledCheckbox(
                        label = stringResource(TLMR.strings.clean_downloads_not_in_library),
                        checked = removeNotInLibrary,
                        onCheckedChange = { removeNotInLibrary = it },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        choosing = false
                        if (cleaner.isQueueBusy()) {
                            context.toast(TLMR.strings.clean_downloads_queue_busy)
                        } else {
                            context.toast(TLMR.strings.clean_downloads_searching)
                            scope.launchNonCancellable {
                                val files = cleaner.find(removeRead, removeNotInLibrary)
                                withUIContext {
                                    if (files.isEmpty()) {
                                        context.toast(TLMR.strings.clean_downloads_nothing)
                                    } else {
                                        found = files
                                    }
                                }
                            }
                        }
                    },
                ) {
                    Text(stringResource(MR.strings.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { choosing = false }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    found?.let { files ->
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text(stringResource(TLMR.strings.pref_clean_downloads)) },
            text = { Text(stringResource(TLMR.strings.clean_downloads_confirm, files.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        found = null
                        scope.launchNonCancellable {
                            val deleted = cleaner.delete(files)
                            withUIContext {
                                context.toast(context.stringResource(TLMR.strings.clean_downloads_done, deleted))
                            }
                        }
                    },
                ) {
                    Text(stringResource(MR.strings.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { found = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    return Preference.PreferenceItem.TextPreference(
        title = stringResource(TLMR.strings.pref_clean_downloads),
        subtitle = stringResource(TLMR.strings.pref_clean_downloads_summary),
        onClick = { choosing = true },
    )
}
