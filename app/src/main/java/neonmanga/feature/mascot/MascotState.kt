package neonmanga.feature.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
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
    private val gazeX = Animatable(0f)
    private val gazeY = Animatable(0f)
    private val closed = Animatable(0f)
    private val angle = Animatable(0f)
    private val rise = Animatable(0f)

    /** -1 (screen left) to 1. */
    val lookX: Float get() = gazeX.value

    /** -1 (up) to 1. */
    val lookY: Float get() = gazeY.value

    /** 0 open to 1 closed. */
    val lids: Float get() = closed.value

    /** Degrees, around the top centre. */
    val swingAngle: Float get() = angle.value

    /** Height above rest, as a fraction of the mascot's size. */
    val lift: Float get() = rise.value

    suspend fun look(x: Float, y: Float = 0f, spec: AnimationSpec<Float> = spring()) {
        val toX = x.coerceIn(-1f, 1f)
        val toY = y.coerceIn(-1f, 1f)
        if (animationsOff()) {
            gazeX.snapTo(toX)
            gazeY.snapTo(toY)
            return
        }
        coroutineScope {
            launch { gazeX.animateTo(toX, spec) }
            launch { gazeY.animateTo(toY, spec) }
        }
    }

    /** Holds the eyes at [amount] closed, 0 to 1. */
    suspend fun closeEyes(amount: Float = 1f, spec: AnimationSpec<Float> = tween(BLINK_CLOSE_MS)) {
        if (animationsOff()) closed.snapTo(amount) else closed.animateTo(amount, spec)
    }

    suspend fun blink() {
        if (animationsOff()) return
        closed.animateTo(1f, tween(BLINK_CLOSE_MS))
        closed.animateTo(0f, tween(BLINK_OPEN_MS))
    }

    /** One push; it swings and settles. */
    suspend fun swing(degrees: Float = 10f) {
        if (animationsOff()) return
        angle.snapTo(degrees)
        angle.animateTo(0f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessVeryLow))
    }

    /** One hop. */
    suspend fun bounce(height: Float = 0.08f) {
        if (animationsOff()) return
        rise.animateTo(height, tween(HOP_UP_MS))
        rise.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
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
