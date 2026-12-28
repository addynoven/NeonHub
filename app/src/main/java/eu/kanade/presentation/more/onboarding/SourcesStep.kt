package eu.kanade.presentation.more.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.defaults.DefaultSourcesConfig
import eu.kanade.domain.ui.defaults.SuggestedSources
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/** The suggested sources. Next accepts them; choosing yourself is one button and one dialog answer. */
internal class SourcesStep(
    private val suggested: () -> List<SuggestedSources>,
    private val skipped: () -> Boolean,
    private val onSkippedChange: (Boolean) -> Unit,
) : OnboardingStep {

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        var showDialog by rememberSaveable { mutableStateOf(false) }
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (skipped()) {
                Text(
                    text = stringResource(TLMR.strings.onboarding_sources_skipped_heading),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(TLMR.strings.onboarding_sources_skipped_description),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = { onSkippedChange(false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(TLMR.strings.onboarding_sources_set_up))
                }
            } else {
                Text(
                    text = stringResource(TLMR.strings.onboarding_sources_heading),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(TLMR.strings.onboarding_sources_description),
                    style = MaterialTheme.typography.bodyMedium,
                )
                suggested().forEach { group -> SourceGroup(group) }
                TextButton(
                    onClick = { showDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(TLMR.strings.onboarding_sources_choose_myself))
                }
            }
        }

        if (showDialog) {
            AlertDialog(
                onDismissRequest = { showDialog = false },
                title = { Text(stringResource(TLMR.strings.onboarding_sources_dialog_title)) },
                text = { Text(stringResource(TLMR.strings.onboarding_sources_dialog_text)) },
                confirmButton = {
                    TextButton(onClick = { showDialog = false }) {
                        Text(stringResource(TLMR.strings.onboarding_sources_set_up))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDialog = false
                            onSkippedChange(true)
                        },
                    ) {
                        Text(stringResource(TLMR.strings.onboarding_sources_skip))
                    }
                },
            )
        }
    }

    @Composable
    private fun SourceGroup(group: SuggestedSources) {
        val title = when (group.key) {
            DefaultSourcesConfig.KEY_MANGA -> TLMR.strings.content_type_manga
            DefaultSourcesConfig.KEY_NOVELS -> TLMR.strings.content_type_novels
            else -> TLMR.strings.content_type_anime
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                group.entries.forEach {
                    Text(text = it.name.ifBlank { it.id }, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
