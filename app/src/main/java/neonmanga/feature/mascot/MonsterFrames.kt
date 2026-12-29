package neonmanga.feature.mascot

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlin.coroutines.coroutineContext

/** The longest step, so a dropped frame cannot make a spring jump. */
private const val MAX_STEP = 0.032f

/**
 * Something a moment animates. [frame] changes on every step and is read while drawing, so the
 * screen around it never recomposes.
 */
abstract class MonsterScene internal constructor() {
    var frame by mutableIntStateOf(0)
        private set

    private var wakes by mutableIntStateOf(0)

    /** Something changed from outside; step again until it settles. */
    fun wake() {
        wakes++
    }

    /** Runs the scene whenever it is woken, one run at a time. */
    suspend fun drive() {
        snapshotFlow { wakes }.collect { run() }
    }

    protected abstract fun onStep(dt: Float)

    /** Whether anything is still moving. */
    abstract val busy: Boolean

    fun step(dt: Float) {
        onStep(dt)
        frame++
    }

    /** Steps once per screen frame until nothing moves. */
    suspend fun run() {
        var last = withFrameNanos { it }
        do {
            val now = withFrameNanos { it }
            // The system's animator scale, so slow motion is slow here too.
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
            step(minOf(MAX_STEP, (now - last) / 1e9f / scale))
            last = now
        } while (busy)
    }
}

@Composable
internal fun Drive(scene: MonsterScene) {
    LaunchedEffect(scene) { scene.drive() }
}

internal fun Context.animationsOff(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** "Remove animations" in the system settings: nothing may travel. */
@Composable
internal fun rememberAnimationsOff(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.animationsOff() }
}

/** Rays and stars are ink on a light theme and paper on a dark one, so they show on both. */
@Composable
internal fun monsterSpark(): Color =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) MascotInkColor else MascotPaperColor

/** A canvas in dp, the approved page's unit, so its numbers are used as they are. */
@Composable
internal fun DpCanvas(modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) {
    Canvas(modifier = modifier) {
        scale(density, density, Offset.Zero) { draw() }
    }
}

/** A tap with no ripple: the monsters must not look like buttons. */
internal fun Modifier.pointerTap(onTap: () -> Unit): Modifier = pointerInput(Unit) { detectTapGestures { onTap() } }
