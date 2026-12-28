package eu.kanade.presentation.easteregg

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.TransformOrigin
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

/** How far past the top the list has to be dragged before the mascot drops in. */
private val PULL_DISTANCE = 220.dp

// Hanging upside down, OVERHANG of the head stays behind the edge,
// which leaves room for the spring and the swing to move without showing where the art is cut off.
private val HEAD_WIDTH = 87.dp
private val HEAD_HEIGHT = 56.dp
private val OVERHANG = 10.dp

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
fun MascotPeek(state: MascotPeekState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // 0 is hidden, 1 is hanging at rest.
    val drop = remember { Animatable(0f) }
    val swing = remember { Animatable(0f) }
    // -1 looks one way, 1 the other, 0 at the user.
    val look = remember { Animatable(0f) }
    val lids = remember { Animatable(0f) }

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
        if (isStill()) {
            drop.snapTo(1f)
            delay(1_500)
            drop.snapTo(0f)
        } else {
            coroutineScope {
                launch { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
                launch {
                    swing.animateTo(
                        0f,
                        keyframes {
                            durationMillis = 2_200
                            0f at 150
                            4f at 450
                            -3.2f at 850
                            2.2f at 1_250
                            -1.2f at 1_650
                            0.5f at 1_950
                        },
                    )
                }
                delay(500)
                look.animateTo(-1f, tween(180))
                delay(250)
                look.animateTo(1f, tween(260))
                delay(250)
                look.animateTo(0f, tween(180))
                delay(200)
                lids.animateTo(1f, tween(80))
                lids.animateTo(0f, tween(120))
                delay(300)
            }
            drop.animateTo(1.12f, tween(160))
            drop.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
        }
        state.playing = false
    }

    Box(
        modifier = modifier.fillMaxWidth().height(HEAD_HEIGHT + OVERHANG).clipToBounds(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .size(HEAD_WIDTH, HEAD_HEIGHT)
                .graphicsLayer {
                    alpha = if (drop.value > 0f) 1f else 0f
                    translationY = -HEAD_HEIGHT.toPx() + drop.value * (HEAD_HEIGHT - OVERHANG).toPx()
                    transformOrigin = TransformOrigin(0.5f, OVERHANG / HEAD_HEIGHT)
                    rotationZ = swing.value
                },
        ) {
            PeekingMascot(look = { look.value }, lids = { lids.value }, modifier = Modifier.fillMaxSize())
        }
    }
}
