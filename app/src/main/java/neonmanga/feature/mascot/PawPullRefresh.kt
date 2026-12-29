package neonmanga.feature.mascot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.PullRefreshArt

/** Where the list has to be to start a refresh, and where it waits while the paw works, in dp. */
private const val TRIGGER = 78f
private const val HELD = 112f
private const val AWAY = -116f
private const val START_GRACE_SECONDS = 0.5f

/** What the paw is doing, stepped by the frame loop. The numbers are the approved page's. */
internal class PawScene : MonsterScene() {
    private enum class Mode { Idle, Pull, Work, Leave }

    private var mode = Mode.Idle
    private val script = Runner()

    val gap = Spr(0f, 260f, 0.85f)
    val x = Spr(0f, 170f, 0.7f)
    val y = Spr(AWAY, 330f, 0.62f)
    val open = Spr(0.5f, 500f, 0.6f)
    val dir = Spr(0f, 200f, 0.45f)
    val cover = Spr(154f, 260f, 0.7f)
    var coverShown = false
        private set
    var coverHeld = false
        private set
    val paw = Paw(34f)

    /** The paw left because the refresh took too long; the plain circle is in charge. */
    var handedOver by mutableStateOf(false)
        private set

    var refreshing = false
    var items: Int? = null

    private var itemsBefore: Int? = null
    private var failuresBefore = 0
    private var startedRefreshing = false
    private var working = 0f
    private var drag = 0f

    val pulling: Boolean get() = mode == Mode.Pull
    val visible: Boolean get() = mode != Mode.Idle

    override val busy: Boolean
        get() = mode != Mode.Idle || script.running || !gap.resting || !y.resting

    /** Follows the finger; [delta] and the drag are in dp. */
    fun pull(delta: Float): Boolean {
        if (mode != Mode.Idle && mode != Mode.Pull) return false
        if (mode == Mode.Idle) {
            if (delta <= 0f) return false
            drag = 0f
            coverShown = false
            y.set(-50f)
            x.set(0f)
            dir.set(0f)
            mode = Mode.Pull
        }
        drag = (drag + delta).coerceAtLeast(0f)
        gap.set(resist(drag))
        if (drag == 0f) mode = Mode.Idle
        wake()
        return true
    }

    /** The finger let go. Returns whether that starts a refresh. */
    fun release(): Boolean {
        if (mode != Mode.Pull) return false
        wake()
        if (gap.v <= TRIGGER) {
            mode = Mode.Idle
            gap.k = 300f
            gap.t = 0f
            y.t = AWAY
            return false
        }
        mode = Mode.Work
        itemsBefore = items
        failuresBefore = RefreshFailures.count
        startedRefreshing = false
        working = 0f
        gap.k = 260f
        gap.t = HELD
        script.go(pawing())
        return true
    }

    private fun pawing() = sequence {
        val spots = floatArrayOf(-18f, 20f, -6f)
        var i = 0
        while (true) {
            val spot = spots[i % spots.size]
            x.t = spot
            dir.t = -spot * 0.35f
            y.t = 16f
            open.t = 1.1f
            yield(0.34f)
            y.t = 46f
            yield(0.15f)
            open.t = -0.05f
            yield(0.13f)
            y.t = 20f
            yield(0.26f)
            open.t = 0.8f
            dir.t += if (i % 2 == 1) 14f else -14f
            yield(0.22f)
            i++
        }
    }

    private fun leaving(end: PawEnd) = sequence {
        when (end) {
            PawEnd.Arrived -> {
                coverShown = true
                cover.set(154f)
                cover.t = 62f
                x.t = 0f
                dir.t = 0f
                y.t = 22f
                open.t = 1.15f
                yield(0.3f)
                y.t = 42f
                yield(0.14f)
                open.t = 0f
                yield(0.16f)
                coverHeld = true
                y.t = -136f
                yield(0.12f)
                gap.t = 0f
                yield(0.5f)
                coverShown = false
                coverHeld = false
            }

            PawEnd.Empty -> {
                x.t = 0f
                y.t = 24f
                open.t = 1.1f
                for (turn in floatArrayOf(22f, -22f, 14f)) {
                    dir.t = turn
                    yield(0.15f)
                }
                dir.t = 0f
                yield(0.1f)
                y.t = AWAY
                yield(0.1f)
                gap.t = 0f
                yield(0.4f)
            }

            PawEnd.Neutral -> {
                y.t = AWAY
                open.t = 0.8f
                gap.t = 0f
                yield(0.3f)
            }
        }
    }

    override fun onStep(dt: Float) {
        if (mode == Mode.Work) {
            working += dt
            startedRefreshing = startedRefreshing || refreshing
            val finished = !refreshing && (startedRefreshing || working >= START_GRACE_SECONDS)
            if (refreshing && working >= PAW_HANDOVER_SECONDS) {
                handedOver = true
                mode = Mode.Leave
                script.go(leaving(PawEnd.Neutral))
            } else if (finished) {
                mode = Mode.Leave
                val failed = RefreshFailures.count != failuresBefore
                script.go(leaving(pawEnd(itemsBefore, items, failed)))
            }
        }
        script.step(dt)
        if (mode == Mode.Pull) {
            y.t = gap.v - 50f
            open.t = (gap.v / TRIGGER).coerceIn(0.1f, 1.1f)
            x.t = 0f
        }
        listOf(gap, x, y, open, dir, cover).forEach { it.step(dt) }
        if (mode == Mode.Leave && !script.running) mode = Mode.Idle
        if (mode == Mode.Idle && gap.resting) gap.set(gap.t)
    }

    fun refreshingChanged(now: Boolean) {
        refreshing = now
        if (!now) handedOver = false
    }
}

private val CoverImage by lazy {
    Path().apply {
        moveTo(-18f, 30f)
        lineTo(-4f, 16f)
        lineTo(6f, 26f)
        lineTo(18f, 12f)
        lineTo(18f, 42f)
        quadraticTo(18f, 47f, 13f, 47f)
        lineTo(-13f, 47f)
        quadraticTo(-18f, 47f, -18f, 42f)
        close()
    }
}

/** The chapter the paw pulls up. */
private fun DrawScope.drawCover() {
    val rect = RoundRect(-18f, -2f, 18f, 47f, 5f, 5f)
    val card = Path().apply { addRoundRect(rect) }
    drawPath(card, MascotCoverColor)
    drawPath(card, MascotPaperColor, style = Stroke(2f))
    drawPath(CoverImage, MascotTanColor)
}

/** [top] is where the screen's bars end, in dp; the paw reaches down from there. */
internal fun DrawScope.drawPawScene(scene: PawScene, top: Float) {
    val width = size.width / density
    val centre = width / 2
    clipRect(top = top, left = 0f, right = width, bottom = size.height / density) {
        translate(0f, top) {
            val x = scene.x.v
            val bend = (-scene.x.u * 0.05f - scene.dir.v * 0.3f).coerceIn(-26f, 26f)
            with(scene.paw) {
                draw(
                    ax = centre + x * 0.25f,
                    ay = -166f,
                    x = centre + x,
                    y = scene.y.v,
                    dir = scene.dir.v,
                    open = scene.open.v,
                    bend = bend,
                )
            }
            if (scene.coverShown) {
                val at = if (scene.coverHeld) {
                    Offset(centre + x, scene.y.v + 16f)
                } else {
                    Offset(centre, scene.cover.v)
                }
                translate(at.x, at.y) { drawCover() }
            }
        }
    }
}

/**
 * The paw pull to refresh. It only answers the gesture: a refresh started by code shows the plain
 * circle, as does one the paw gave up waiting for.
 */
object PawRefresh : PullRefreshArt {
    @Composable
    override fun PullRefresh(
        refreshing: Boolean,
        enabled: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        indicatorPadding: PaddingValues,
        items: Int?,
        content: @Composable () -> Unit,
    ) {
        val scene = remember { PawScene() }
        val state = rememberPullToRefreshState()
        val density = LocalDensity.current.density
        val top = indicatorPadding.calculateTopPadding().value
        SideEffect {
            scene.items = items
            scene.refreshingChanged(refreshing)
        }
        Drive(scene)

        val connection = remember(scene, density, enabled, onRefresh) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || !scene.pulling || available.y >= 0f) {
                        return Offset.Zero
                    }
                    scene.pull(available.y / density)
                    return Offset(0f, available.y)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (!enabled || scene.refreshing) return Offset.Zero
                    if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                    return if (scene.pull(available.y / density)) Offset(0f, available.y) else Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val pulled = scene.pulling
                    if (scene.release()) onRefresh()
                    return if (pulled) available else Velocity.Zero
                }
            }
        }

        // The plain circle: for refreshes the paw has nothing to do with.
        val plain = refreshing && (!scene.visible || scene.handedOver)
        Box(
            modifier = modifier
                .pullToRefresh(isRefreshing = plain, state = state, enabled = false, onRefresh = {})
                .nestedScroll(connection),
            propagateMinConstraints = true,
        ) {
            DpCanvas(Modifier.matchParentSize()) {
                scene.frame
                if (scene.visible) drawPawScene(scene, top)
            }
            Box(
                modifier = Modifier.graphicsLayer {
                    scene.frame
                    translationY = scene.gap.v.coerceAtLeast(0f).dp.toPx()
                },
                propagateMinConstraints = true,
            ) {
                content()
            }
            Box(
                modifier = Modifier.matchParentSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                PullToRefreshDefaults.Indicator(
                    modifier = Modifier.padding(indicatorPadding),
                    isRefreshing = plain,
                    state = state,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
