package eu.kanade.presentation.easteregg

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import neonmanga.feature.mascot.Mascot
import neonmanga.feature.mascot.MascotPose
import neonmanga.feature.mascot.MascotState
import neonmanga.feature.mascot.rememberMascotState

/** How far past the top the list has to be dragged before the mascot drops in. */
private val PULL_DISTANCE = 220.dp

// The peeking pose is a square. Hanging from the edge, OVERHANG of its top stays behind it, which hides
// most of the grin and leaves room for the spring. The horns end CONTENT of the way down the square.
private val SIZE = 68.dp
private val OVERHANG = 27.dp
private const val CONTENT = 0.91f

private const val SURPRISE_DELAY_MS = 250L
private const val SURPRISE_HOP = 0.12f

class MascotPeekState(private val threshold: Float) {
    /** 0 to 1, how close the current drag is to the threshold. */
    var progress by mutableFloatStateOf(0f)
        private set
    var playing by mutableStateOf(false)

    private var pulled = 0f

    /** One drag drops the mascot at most once. */
    private var armed = true

    private fun pullTo(distance: Float) {
        pulled = distance.coerceIn(0f, threshold)
        progress = pulled / threshold
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (pulled > 0f && available.y < 0f) pullTo(pulled + available.y)
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || playing || !armed) return Offset.Zero
            if (available.y > 0f) {
                pullTo(pulled + available.y)
                if (pulled >= threshold) {
                    armed = false
                    playing = true
                    pullTo(0f)
                }
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            armed = true
            pullTo(0f)
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberMascotPeek(): MascotPeekState {
    val threshold = with(LocalDensity.current) { PULL_DISTANCE.toPx() }
    return remember(threshold) { MascotPeekState(threshold) }
}

/**
 * The Neon Hub mascot hanging upside down from the top edge. [modifier] sets where that edge is.
 * Everything that moves is read while drawing, so the list behind never recomposes.
 */
@Composable
fun MascotPeek(state: MascotPeekState, logo: MascotState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // 0 is hidden, 1 is hanging at rest.
    val drop = remember { Animatable(0f) }
    val mascot = rememberMascotState(idleBlink = false)

    // "Remove animations" in the system settings.
    fun isStill() =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    // Follows the finger with resistance, and springs back when it lets go early.
    LaunchedEffect(state) {
        snapshotFlow { state.progress }.collectLatest { progress ->
            if (state.playing || isStill()) return@collectLatest
            if (progress > 0f) {
                drop.snapTo(0.5f * (1f - (1f - progress) * (1f - progress)))
            } else {
                drop.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 500f))
            }
        }
    }

    LaunchedEffect(state.playing) {
        if (!state.playing) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        // The logo monster hops in surprise and looks up at the visitor until it has gone. The eyes alone
        // move about 1dp, which nobody sees.
        val watching = launch {
            launch { logo.look(0f, -1f) }
            delay(SURPRISE_DELAY_MS)
            logo.bounce(SURPRISE_HOP)
        }
        if (isStill()) {
            drop.snapTo(1f)
            delay(1_500)
            drop.snapTo(0f)
        } else {
            coroutineScope {
                launch { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
                delay(150)
                val swinging = launch { mascot.swing(4f) }
                delay(350)
                mascot.look(-1f)
                delay(150)
                mascot.look(1f)
                delay(150)
                mascot.look(0f)
                delay(150)
                mascot.blink()
                delay(300)
                swinging.cancel()
            }
            drop.animateTo(1.12f, tween(160))
            drop.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
        }
        watching.cancel()
        logo.look(0f, 0f)
        state.playing = false
    }

    Box(
        modifier = modifier.fillMaxWidth().height(SIZE).clipToBounds(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Mascot(
            pose = MascotPose.Peeking,
            state = mascot,
            modifier = Modifier
                .graphicsLayer {
                    val hidden = -SIZE.toPx() * CONTENT
                    alpha = if (drop.value > 0f) 1f else 0f
                    translationY = hidden + drop.value * (-OVERHANG.toPx() - hidden)
                }
                .size(SIZE),
        )
    }
}
