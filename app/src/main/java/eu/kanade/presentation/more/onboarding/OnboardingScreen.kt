package eu.kanade.presentation.more.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.defaults.suggested
import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.OnboardingStepKind
import eu.kanade.domain.ui.model.onboardingPlan
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.RocketLaunch
import neonmanga.feature.mascot.Mascot
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.InfoScreen

/**
 * The first-run wizard. [onComplete] gets the content types to show and whether to install the suggested
 * sources.
 */
@Composable
fun OnboardingScreen(
    onComplete: (visibility: ContentVisibility, installSources: Boolean) -> Unit,
    onRestoreBackup: () -> Unit,
) {
    val slideDistance = rememberSlideDistance()
    val context = LocalContext.current
    val modePreferences = remember { context.appGraph.modePreferences }
    val defaultSources = remember { context.appGraph.defaultSourcesManager }
    // Opened again from Settings: start from what is set now instead of the first-run defaults
    val alreadyOnboarded = remember { context.appGraph.basePreferences.shownOnboardingFlow.get() }

    val offerLive = remember { modePreferences.liveAvailable() }

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    val initial = remember {
        if (alreadyOnboarded) modePreferences.visibility() else ContentVisibility()
    }
    var manga by rememberSaveable { mutableStateOf(initial.manga) }
    var novels by rememberSaveable { mutableStateOf(initial.novels) }
    var anime by rememberSaveable { mutableStateOf(initial.anime) }
    var live by rememberSaveable { mutableStateOf(initial.live) }
    // An existing user running the setup again gets nothing installed unless they ask for it
    var skipSources by rememberSaveable { mutableStateOf(alreadyOnboarded) }

    var config by remember { mutableStateOf(defaultSources.config()) }
    // The list shown has to be the list installed, so pick up the current one if there is a connection
    LaunchedEffect(Unit) {
        defaultSources.refreshConfig()
        config = defaultSources.config()
    }

    val visibility = ContentVisibility(manga = manga, novels = novels, anime = anime, live = live)

    val stepsByKind = remember {
        mapOf(
            OnboardingStepKind.CONTENT_TYPES to ContentTypesStep(
                visibility = { ContentVisibility(manga = manga, novels = novels, anime = anime, live = live) },
                onChange = {
                    manga = it.manga
                    novels = it.novels
                    anime = it.anime
                    live = it.live
                },
                onRestoreBackup = onRestoreBackup,
                offerLive = offerLive,
            ),
            OnboardingStepKind.SOURCES to SourcesStep(
                suggested = {
                    config.suggested(ContentVisibility(manga = manga, novels = novels, anime = anime, live = live))
                },
                skipped = { skipSources },
                onSkippedChange = { skipSources = it },
            ),
            OnboardingStepKind.THEME to ThemeStep(),
            OnboardingStepKind.STORAGE to StorageStep(),
            OnboardingStepKind.PERMISSION to PermissionStep(),
            OnboardingStepKind.GUIDES to GuidesStep(onRestoreBackup = onRestoreBackup),
        )
    }
    val hasSources = config.suggested(visibility).isNotEmpty()
    val steps = onboardingPlan(hasSources).map { stepsByKind.getValue(it) }
    // The number of steps depends on the ticked types and the config, so the saved index can be out of range
    val index = currentStep.coerceIn(0, steps.lastIndex)
    val step = steps[index]
    val isLastStep = index == steps.lastIndex

    BackHandler(enabled = index != 0, onBack = { currentStep = index - 1 })

    InfoScreen(
        icon = MaterialSymbols.Rounded.RocketLaunch,
        header = { Mascot(modifier = Modifier.size(96.dp)) },
        headingText = stringResource(MR.strings.onboarding_heading),
        subtitleText = stringResource(MR.strings.onboarding_description),
        acceptText = stringResource(
            if (isLastStep) {
                MR.strings.onboarding_action_finish
            } else {
                MR.strings.onboarding_action_next
            },
        ),
        canAccept = step.isComplete,
        onAcceptClick = {
            if (isLastStep) {
                onComplete(
                    // Not offered: leave it as it is, a backup restored during setup may have turned it on
                    if (offerLive) visibility else visibility.copy(live = modePreferences.showLive.get()),
                    hasSources && !skipSources,
                )
            } else {
                currentStep = index + 1
            }
        },
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = MaterialTheme.padding.small)
                .clip(MaterialTheme.shapes.small)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)),
        ) {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    materialSharedAxisX(
                        forward = targetState > initialState,
                        slideDistance = slideDistance,
                    )
                },
                label = "stepContent",
            ) {
                steps[it.coerceIn(0, steps.lastIndex)].Content()
            }
        }
    }
}
