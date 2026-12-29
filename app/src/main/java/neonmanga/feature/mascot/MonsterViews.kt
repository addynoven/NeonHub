package neonmanga.feature.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.system.isOnline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.EmptyScreenArt
import tachiyomi.presentation.core.screens.EmptyScreenKind
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha
import kotlin.random.Random

private const val ONLINE_POLL_MS = 1_000L
private const val HAPPY_MS = 1_300L
private const val BLINK_MIN_MS = 2_600L
private const val BLINK_MAX_MS = 5_600L
private const val SLEEPER_SQUARE = 160f
private const val SLEEPER_LEFT = 56f
private const val SLEEPER_TOP = 54f

/** Settings, Appearance: the switch for the monster's moments. Easter eggs stay either way. */
@Composable
fun monsterMomentsOn(): Boolean {
    val context = LocalContext.current
    val preference = remember { context.appGraph.uiPreferences.monsterMoments }
    val on by preference.collectAsState()
    return on
}

/**
 * The stage of one moment. [play] starts it; with system animations off it only strikes its pose.
 */
@Composable
internal fun Stage(scene: StageScene, modifier: Modifier = Modifier, play: () -> Unit = {}) {
    val still = rememberAnimationsOff()
    val spark = monsterSpark()
    if (!still) Drive(scene)
    LaunchedEffect(scene) {
        if (still) {
            scene.settle()
            scene.step(0f)
        } else {
            play()
        }
    }
    LaunchedEffect(scene, still) {
        val who = scene.blinker ?: return@LaunchedEffect
        while (!still) {
            delay(Random.nextLong(BLINK_MIN_MS, BLINK_MAX_MS))
            who.blink()
            scene.wake()
        }
    }
    Canvas(
        modifier = modifier
            .widthIn(max = STAGE_WIDTH.dp)
            .fillMaxWidth()
            .aspectRatio(STAGE_WIDTH / scene.height)
            .clipToBounds(),
    ) {
        scene.frame
        val unit = size.width / STAGE_WIDTH
        scale(unit, unit, Offset.Zero) {
            with(scene) { paint(spark) }
        }
    }
}

/** The plain circle, and the page turning monster once a load has taken a while. */
@Composable
internal fun MonsterLoading() {
    val density = LocalDensity.current.density
    var waited by remember { mutableStateOf(0L) }
    var room by remember { mutableStateOf(Size.Zero) }
    LaunchedEffect(Unit) {
        delay(LOADER_DELAY_MS)
        waited = LOADER_DELAY_MS
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { room = Size(it.width / density, it.height / density) },
        contentAlignment = Alignment.Center,
    ) {
        if (loaderShowsMonster(waited, room.width, room.height)) {
            val scene = remember { PagesScene() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Stage(scene) { scene.wake() }
                Text(
                    text = stringResource(MR.strings.loading),
                    modifier = Modifier.secondaryItemAlpha(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            CircularProgressIndicator()
        }
    }
}

/** The sleeping monster, for a list that is simply empty. It does not blink: it should be still. */
@Composable
private fun Asleep() {
    Mascot(
        pose = MascotPose.Sleeping,
        state = rememberMascotState(idleBlink = false),
        modifier = Modifier.size(112.dp),
    )
}

/** What each kind of empty screen shows. An error never gets a monster, unless the phone is offline. */
internal object MonsterEmptyArt : EmptyScreenArt {
    @Composable
    override fun Art(kind: EmptyScreenKind, actions: List<EmptyScreenAction>?, fallback: @Composable () -> Unit) {
        val on = monsterMomentsOn()
        when (kind) {
            EmptyScreenKind.Empty -> Asleep()
            EmptyScreenKind.NoResults -> if (on) NoResults() else Asleep()
            EmptyScreenKind.Error -> if (offlineScreen(kind)) Offline(actions) else fallback()
        }
    }

    /** An error carries whatever the source threw; with no network at all, say just that. */
    @Composable
    override fun message(kind: EmptyScreenKind, message: String): String =
        if (offlineScreen(kind)) stringResource(MR.strings.exception_offline) else message

    /** Whether this is the offline screen. Asked once, so it holds while the monster celebrates. */
    @Composable
    private fun offlineScreen(kind: EmptyScreenKind): Boolean {
        val context = LocalContext.current
        val online = remember { context.isOnline() }
        return showsOffline(kind == EmptyScreenKind.Error, monsterMomentsOn(), online)
    }
}

@Composable
internal fun NoResults(modifier: Modifier = Modifier) {
    val scene = remember { NoResultsScene() }
    Stage(scene, modifier, scene::play)
}

/** When the network comes back: one happy moment, then what was asked for loads. */
@Composable
private fun Offline(actions: List<EmptyScreenAction>?) {
    val context = LocalContext.current
    val scene = remember { OfflineScene() }
    var back by remember { mutableStateOf(false) }
    val retry by rememberUpdatedState(actions?.firstOrNull { it.stringRes == MR.strings.action_retry }?.onClick)
    LaunchedEffect(Unit) {
        while (!context.isOnline()) delay(ONLINE_POLL_MS)
        back = true
        scene.backOnline()
        delay(HAPPY_MS)
        retry?.invoke()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Stage(scene, play = scene::play)
        if (back) {
            Text(
                text = stringResource(TLMR.strings.monster_back_online),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** The night owl's monster, in a square: breathing, and one eye for whoever taps it. */
@Composable
fun SleeperMonster(modifier: Modifier = Modifier) {
    val still = rememberAnimationsOff()
    val spark = monsterSpark()
    val scene = remember { SleeperScene() }
    if (!still) Drive(scene)
    LaunchedEffect(scene) { scene.wake() }
    Canvas(
        modifier = modifier.pointerTap { if (!still) scene.tap() },
    ) {
        scene.frame
        val unit = size.minDimension / SLEEPER_SQUARE
        scale(unit, unit, Offset.Zero) {
            translate(-SLEEPER_LEFT, -SLEEPER_TOP) {
                with(scene) { paint(spark) }
            }
        }
    }
}

/** rawr, over the whole screen. A tap closes it, and it closes itself when the monster has gone. */
@Composable
fun RawrStage(modifier: Modifier = Modifier, onDone: () -> Unit) {
    val still = rememberAnimationsOff()
    val scene = remember { RawrScene() }
    var sized by remember { mutableStateOf(false) }
    if (!still) Drive(scene)
    LaunchedEffect(sized) {
        if (!sized) return@LaunchedEffect
        if (still) {
            scene.settle()
            scene.step(0f)
        } else {
            scene.play()
        }
    }
    val finished by rememberUpdatedState(onDone)
    LaunchedEffect(scene) {
        snapshotFlow { scene.frame }.first { scene.done }
        finished()
    }
    Canvas(
        modifier = modifier
            .onSizeChanged {
                val (unit, top) = rawrPlace(it.width.toFloat(), it.height.toFloat())
                scene.reach = (it.height - top) / unit - scene.height
                sized = true
            }
            .pointerTap(onDone),
    ) {
        scene.frame
        val (unit, top) = rawrPlace(size.width, size.height)
        drawRect(MascotAccent.Lime, alpha = scene.wash.v.coerceIn(0f, 1f))
        translate((size.width - STAGE_WIDTH * unit) / 2, top) {
            scale(unit, unit, Offset.Zero) {
                with(scene) { paint(MascotInkColor) }
            }
        }
    }
}

/** The size of a page unit on a screen this large, and where the stage's top goes. */
private fun rawrPlace(width: Float, height: Float): Pair<Float, Float> {
    val unit = minOf(width / STAGE_WIDTH, height / STAGE_WIDTH)
    return unit to (height - unit * STAGE_WIDTH) / 2
}

/** Above the list of a search over all sources that found nothing anywhere. */
@Composable
fun SearchFoundNothing() {
    if (!monsterMomentsOn()) return
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        NoResults()
    }
}
