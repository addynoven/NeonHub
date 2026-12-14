package eu.kanade.presentation.more.onboarding

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.AppMode
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/** First question: Simple or Standard (today's app). Also offers restoring a backup straight away. */
internal class ModeStep(
    private val selected: () -> AppMode?,
    private val onSelect: (AppMode) -> Unit,
    private val onRestoreBackup: () -> Unit,
) : OnboardingStep {

    override val isComplete: Boolean
        get() = selected() != null

    @Composable
    override fun Content() {
        Column(
            // No scroll here: the InfoScreen around every onboarding step already scrolls its content
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(TLMR.strings.onboarding_mode_heading),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            ModeCard(
                selected = selected() == AppMode.SIMPLE,
                onClick = { onSelect(AppMode.SIMPLE) },
                icon = Icons.Outlined.AutoStories,
                title = stringResource(TLMR.strings.onboarding_mode_simple_title),
                description = stringResource(TLMR.strings.onboarding_mode_simple_description),
                badge = null,
            )
            ModeCard(
                selected = selected() == AppMode.ADVANCED,
                onClick = { onSelect(AppMode.ADVANCED) },
                icon = Icons.Outlined.Tune,
                title = stringResource(TLMR.strings.onboarding_mode_advanced_title),
                description = stringResource(TLMR.strings.onboarding_mode_advanced_description),
                badge = stringResource(TLMR.strings.onboarding_mode_recommended),
            )
            TextButton(onClick = onRestoreBackup, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(TLMR.strings.onboarding_mode_restore))
            }
        }
    }
}

@Composable
private fun ModeCard(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    title: String,
    description: String,
    badge: String?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "modeCardScale",
    )
    // The step sits on surfaceVariant, so an unselected card uses surface to stay visible against it
    val container = if (selected) colors.primaryContainer else colors.surface
    val onContainer = if (selected) colors.onPrimaryContainer else colors.onSurface

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp)
            .scale(scale)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = onContainer),
        border = BorderStroke(
            width = if (selected) 3.dp else 1.dp,
            color = if (selected) colors.primary else colors.outline,
        ),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                if (badge != null) {
                    Surface(shape = RoundedCornerShape(50), color = colors.primary, contentColor = colors.onPrimary) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = onContainer,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )
            }
        }
    }
}
