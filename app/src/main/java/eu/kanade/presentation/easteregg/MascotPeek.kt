package eu.kanade.presentation.easteregg

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mihon.app.di.appGraph
import neonmanga.feature.mascot.DpCanvas
import neonmanga.feature.mascot.Drive
import neonmanga.feature.mascot.PeekScene
import neonmanga.feature.mascot.drawPeekScene
import neonmanga.feature.mascot.monsterSpark
import neonmanga.feature.mascot.rememberAnimationsOff
import kotlin.random.Random

private const val BLINK_MIN_MS = 2_600L
private const val BLINK_MAX_MS = 5_600L

/**
 * The More screen's monsters: the head that drops in upside down when the page is pulled down, and
 * the logo monster that watches it and answers a poke.
 */
@Composable
fun rememberMascotPeek(): PeekScene {
    val context = LocalContext.current
    val still = rememberAnimationsOff()
    val haptics = LocalHapticFeedback.current
    val preferences = remember { context.appGraph.uiPreferences }
    val scene = remember { PeekScene(preferences.peekPulls, preferences.peekLastRare, Random::nextFloat) }
    SideEffect {
        scene.still = still
        scene.onDrop = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    Drive(scene)
    LaunchedEffect(scene, still) {
        while (!still) {
            delay(Random.nextLong(BLINK_MIN_MS, BLINK_MAX_MS))
            scene.blink()
        }
    }
    return scene
}

/**
 * How far above the screen the list reaches. A list cuts off what is above its own top, and that edge
 * slides down with it, over the monster that stays behind. Add it to the list's top content padding.
 */
val MascotPeekRoom = 200.dp

/** For the list of the screen: it is pulled here, and slides down to make room. */
@Composable
fun Modifier.mascotPeekContent(scene: PeekScene): Modifier {
    val density = LocalDensity.current.density
    val connection = remember(scene, density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f) return Offset.Zero
                return if (scene.drag(available.y / density)) Offset(0f, available.y) else Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                return if (scene.drag(available.y / density)) Offset(0f, available.y) else Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                return if (scene.release()) available else Velocity.Zero
            }
        }
    }
    return this
        .nestedScroll(connection)
        // Stays put, so nothing in the taller list shows above the screen's own place.
        .clipToBounds()
        .graphicsLayer {
            scene.frame
            translationY = scene.slide.dp.toPx()
        }
        .layout { measurable, constraints ->
            val room = MascotPeekRoom.roundToPx()
            val height = constraints.maxHeight
            val list = measurable.measure(constraints.copy(minHeight = height + room, maxHeight = height + room))
            layout(list.width, height) { list.place(0, -room) }
        }
}

/** For the logo monster: a tap pokes it. */
fun Modifier.mascotPoke(scene: PeekScene): Modifier = pointerInput(scene) {
    detectTapGestures { at ->
        val reach = 35.dp.toPx()
        scene.poke((at.x - size.width / 2f) / reach, (at.y - size.height / 2f) / reach, SystemClock.uptimeMillis())
    }
}

/** Over the whole screen, taking no touches. [top] is where the screen's content begins. */
@Composable
fun MascotPeek(scene: PeekScene, top: Dp) {
    val spark = monsterSpark()
    DpCanvas(Modifier.fillMaxSize()) {
        scene.frame
        clipRect(top = top.value, left = 0f, right = size.width / density, bottom = size.height / density) {
            drawPeekScene(scene, top.value, spark)
        }
    }
}
