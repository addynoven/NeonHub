package neonmanga.feature.mascot

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.data.updater.RELEASE_URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import mihon.core.navigation.HomeRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.NewUpdateRoute
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private const val CHEER_MS = 3_500L
private const val FINISHED_MS = 4_200L
private const val BLINK_MS = 3_800L
private val Lime = Color(0xFFB6FF00)

/**
 * Everything that comes up over the app. None of it is in the reader or the player, which are
 * activities of their own.
 *
 * @param plainStart the app was just opened from its icon.
 */
@Composable
fun MonsterOverlays(plainStart: Boolean) {
    val context = LocalContext.current
    val on = monsterMomentsOn()

    WatchDownloads(on)

    val navigator = LocalNavigator.current
    val preferences = remember { context.appGraph.uiPreferences }
    val info = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val version = remember { PackageInfoCompat.getLongVersionCode(info).toInt() }
    // Saveable, so a card still waiting is not lost when the activity is recreated.
    var waiting by rememberSaveable { mutableStateOf(false) }
    CancelOnNewIntent { waiting = false }

    LaunchedEffect(Unit) {
        val step = whatsNewStep(
            seenVersion = preferences.monsterWhatsNewSeen.get(),
            version = version,
            freshInstall = info.firstInstallTime == info.lastUpdateTime,
            plainStart = plainStart,
            hasText = whatsNewFor(version) != null,
        )
        if (step == WhatsNewStep.Show) waiting = true
        if (step == WhatsNewStep.Remember) preferences.monsterWhatsNewSeen.set(version)
    }

    val playing = MonsterEvents.playing
    val onMainTab = navigator.current == HomeRoute
    LaunchedEffect(waiting, onMainTab, playing) {
        if (whatsNewMayShow(waiting, onMainTab) && MonsterEvents.offer(MonsterMoment.WhatsNew)) waiting = false
    }
    Panel(
        visible = playing == MonsterMoment.FinishedSeries,
        onShown = {
            delay(FINISHED_MS)
            MonsterEvents.finish(MonsterMoment.FinishedSeries)
        },
    ) {
        val scene = remember { FinishedScene() }
        Stage(scene, play = scene::play)
        Text(
            text = stringResource(TLMR.strings.monster_finished_series, MonsterEvents.finishedTitle),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
    if (playing == MonsterMoment.DownloadDone) Cheer()
    // A tap on the update notification can open that page while the card is up: the card steps aside.
    if (playing == MonsterMoment.WhatsNew && navigator.current !is NewUpdateRoute) {
        LaunchedEffect(Unit) { preferences.monsterWhatsNewSeen.set(version) }
        // A debug build can ask for the card before the release that has its text.
        val lines = remember {
            whatsNewFor(BuildConfig.VERSION_CODE)
                ?: whatsNewFor(BuildConfig.VERSION_CODE + 1).takeIf { BuildConfig.DEBUG }.orEmpty()
        }
        WhatsNewCard(lines) { MonsterEvents.finish(MonsterMoment.WhatsNew) }
    }
}

/** A link or a notification that arrives while the card is still waiting calls it off for this run. */
@Composable
private fun CancelOnNewIntent(onCancel: () -> Unit) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    val cancel by rememberUpdatedState(onCancel)
    DisposableEffect(activity) {
        val listener = Consumer<Intent> { if (it.action != Intent.ACTION_MAIN) cancel() }
        activity.addOnNewIntentListener(listener)
        onDispose { activity.removeOnNewIntentListener(listener) }
    }
}

/** Cheers for a queue that empties while the app is in front; one that did so behind stays quiet. */
@Composable
private fun WatchDownloads(on: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(on, lifecycle) {
        if (!on) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val graph = context.appGraph
            val cheer = DownloadCheer()
            combine(graph.mangaDownloadManager.queueState, graph.animeDownloadManager.queueState) { manga, anime ->
                buildMap<String, () -> Boolean> {
                    manga.forEach { put("m${it.chapter.id}") { it.status == MangaDownload.State.DOWNLOADED } }
                    anime.forEach { put("a${it.episode.id}") { it.status == AnimeDownload.State.DOWNLOADED } }
                }
            }.collect { if (cheer.update(it)) MonsterEvents.offer(MonsterMoment.DownloadDone) }
        }
    }
}

/** A panel low on the screen that takes no touches, so nothing under it is blocked. */
@Composable
private fun Panel(visible: Boolean, onShown: suspend () -> Unit, content: @Composable () -> Unit) {
    if (visible) LaunchedEffect(Unit) { onShown() }
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Column(
                modifier = Modifier
                    .padding(bottom = 96.dp)
                    .width(STAGE_WIDTH.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(24.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun Cheer() {
    val scene = remember { CheerScene() }
    LaunchedEffect(Unit) {
        delay(CHEER_MS)
        MonsterEvents.finish(MonsterMoment.DownloadDone)
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        // Above the app's bottom bar
        Box(Modifier.padding(bottom = 80.dp).width(STAGE_WIDTH.dp).clipToBounds()) {
            Stage(scene, play = scene::play)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .graphicsLayer {
                        scene.frame
                        translationY = scene.barSlide.dp.toPx()
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(TLMR.strings.monster_downloads_finished),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** The card after an update. Got it, Back and a tap outside all send it away. */
@Composable
internal fun WhatsNewCard(lines: List<WhatsNewLine>, onGone: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val moments = monsterMomentsOn()
    val still = rememberAnimationsOff()
    // Without the monster, and when nothing may travel, it is a plain card.
    val lively = moments && !still
    val scene = remember { WhatsNewScene() }
    var cardTop by remember { mutableFloatStateOf(0f) }
    var measured by remember { mutableStateOf(false) }
    val spark = monsterSpark()
    val uriHandler = LocalUriHandler.current
    val close = { if (lively) scene.bye() else onGone() }

    BackHandler(onBack = close)
    if (lively) {
        Drive(scene)
        LaunchedEffect(measured) { if (measured) scene.hello() }
        val gone by rememberUpdatedState(onGone)
        LaunchedEffect(scene) {
            snapshotFlow { scene.frame }.first { scene.gone }
            gone()
        }
        LaunchedEffect(scene) {
            while (true) {
                delay(BLINK_MS)
                scene.blink()
            }
        }
    }

    Box(Modifier.fillMaxSize().pointerTap(close), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scene.frame
                    alpha = if (lively) scene.dim else 0.55f
                }
                .background(Color.Black),
        )
        if (lively) {
            DpCanvas(Modifier.fillMaxSize()) {
                scene.frame
                with(scene) { paintBehind(cardTop, spark) }
            }
        }
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(12.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .onGloballyPositioned { cardTop = it.positionInRoot().y / density }
                .onSizeChanged {
                    scene.away = it.height / density + 40f
                    measured = true
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scene.frame
                        // Hidden until the script has placed it, so it does not flash in its place first.
                        alpha = if (lively && scene.frame == 0) 0f else 1f
                        translationY = if (lively) scene.cardSlide.dp.toPx() else 0f
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp))
                    // A tap on the card itself is not a tap outside.
                    .pointerTap {}
                    .padding(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(TLMR.strings.whats_new_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val showHome = context.appGraph.uiPreferences.showHomeTab
                val homeOn by showHome.collectAsState()
                lines.forEach { line -> WhatsNewRow(line, homeOn) { showHome.set(true) } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = {
                            uriHandler.openUri(RELEASE_URL)
                            close()
                        },
                    ) {
                        Text(stringResource(TLMR.strings.whats_new_everything))
                    }
                    Button(
                        onClick = close,
                        colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF111111)),
                    ) {
                        Text(stringResource(TLMR.strings.whats_new_got_it))
                    }
                }
            }
        }
        if (lively) {
            DpCanvas(Modifier.fillMaxSize()) {
                scene.frame
                with(scene) { paintFront(cardTop) }
            }
        }
    }
}

@Composable
private fun WhatsNewRow(line: WhatsNewLine, homeOn: Boolean, onTurnOnHome: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(line.title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(line.body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (line.turnsOnHome) {
            OutlinedButton(
                enabled = !homeOn,
                onClick = onTurnOnHome,
            ) {
                Text(
                    stringResource(
                        if (homeOn) TLMR.strings.whats_new_home_on else TLMR.strings.whats_new_home_turn_on,
                    ),
                )
            }
        }
    }
}
