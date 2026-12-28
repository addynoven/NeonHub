package neonmanga.feature.mascot

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

/**
 * What a [Mascot] is doing. Every value is read while drawing, so animating it recomposes nothing.
 * With system animations off the mascot holds still: it still looks where told, without the travel.
 */
@Stable
class MascotState {
    /** -1 (screen left) to 1. */
    var lookX by mutableFloatStateOf(0f)

    /** -1 (up) to 1. */
    var lookY by mutableFloatStateOf(0f)

    /** 0 open to 1 closed. */
    var lids by mutableFloatStateOf(0f)

    /** Degrees, around the top centre. */
    var swingAngle by mutableFloatStateOf(0f)

    /** Height above rest, as a fraction of the mascot's size. */
    var lift by mutableFloatStateOf(0f)

    /** 0 to 1, how much the left eye stays open while the lids close. */
    var openLeft by mutableFloatStateOf(0f)

    /** The same for the right eye, so one eye can open alone. */
    var openRight by mutableFloatStateOf(0f)

    /** Size of the eyes, 1 at rest. */
    var eyeSize by mutableFloatStateOf(1f)

    /** How far the head has moved down, in art units. */
    var headY by mutableFloatStateOf(0f)

    /** Degrees the head is turned around its neck. */
    var headTurn by mutableFloatStateOf(0f)

    /** Height over width: 1 at rest, below 1 squashed. */
    var squash by mutableFloatStateOf(1f)

    /** Degrees the whole monster is turned around its feet. */
    var turn by mutableFloatStateOf(0f)

    /** Moved down by this many dp. */
    var dropY by mutableFloatStateOf(0f)

    /** Eyes as upturned arcs. */
    var happy by mutableStateOf(false)

    /** Without its right hand, while that one is busy elsewhere. */
    var rightHandAway by mutableStateOf(false)

    /** How far the pupils go, in art units. */
    var reachX by mutableFloatStateOf(11f)
    var reachY by mutableFloatStateOf(9f)

    suspend fun look(x: Float, y: Float = 0f, spec: AnimationSpec<Float> = spring()) {
        val toX = x.coerceIn(-1f, 1f)
        val toY = y.coerceIn(-1f, 1f)
        if (animationsOff()) {
            lookX = toX
            lookY = toY
            return
        }
        coroutineScope {
            launch { animate(lookX, toX, animationSpec = spec) { value, _ -> lookX = value } }
            launch { animate(lookY, toY, animationSpec = spec) { value, _ -> lookY = value } }
        }
    }

    /** Holds the eyes at [amount] closed, 0 to 1. */
    suspend fun closeEyes(amount: Float = 1f, spec: AnimationSpec<Float> = tween(BLINK_CLOSE_MS)) {
        if (animationsOff()) lids = amount else animate(lids, amount, animationSpec = spec) { value, _ -> lids = value }
    }

    suspend fun blink() {
        if (animationsOff()) return
        animate(lids, 1f, animationSpec = tween(BLINK_CLOSE_MS)) { value, _ -> lids = value }
        animate(1f, 0f, animationSpec = tween(BLINK_OPEN_MS)) { value, _ -> lids = value }
    }

    /** One push; it swings and settles. */
    suspend fun swing(degrees: Float = 10f) {
        if (animationsOff()) return
        val settle = spring<Float>(Spring.DampingRatioHighBouncy, Spring.StiffnessVeryLow)
        animate(degrees, 0f, animationSpec = settle) { value, _ -> swingAngle = value }
    }

    /** One hop. */
    suspend fun bounce(height: Float = 0.08f) {
        if (animationsOff()) return
        animate(lift, height, animationSpec = tween(HOP_UP_MS)) { value, _ -> lift = value }
        val land = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)
        animate(height, 0f, animationSpec = land) { value, _ -> lift = value }
    }

    /** Blinks now and then until cancelled. */
    suspend fun idleBlink() {
        while (!animationsOff()) {
            delay(Random.nextLong(IDLE_MIN_MS, IDLE_MAX_MS))
            blink()
        }
    }

    private suspend fun animationsOff() = coroutineContext[MotionDurationScale]?.scaleFactor == 0f

    private companion object {
        const val BLINK_CLOSE_MS = 80
        const val BLINK_OPEN_MS = 120
        const val HOP_UP_MS = 140
        const val IDLE_MIN_MS = 2_500L
        const val IDLE_MAX_MS = 7_000L
    }
}

@Composable
fun rememberMascotState(idleBlink: Boolean = true): MascotState {
    val state = remember { MascotState() }
    if (idleBlink) LaunchedEffect(state) { state.idleBlink() }
    return state
}
