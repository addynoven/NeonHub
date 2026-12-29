package neonmanga.feature.mascot

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tan

/*
 * The smaller moments, each a port of its script on the approved page. They draw on a stage 272 wide,
 * in dp, and their numbers are the page's.
 */

internal const val STAGE_WIDTH = 272f

private val SkullParts = listOf(
    MascotPart.HornLeft,
    MascotPart.HornRight,
    MascotPart.Head,
    MascotPart.Cheeks,
    MascotPart.EyeLeft,
    MascotPart.EyeRight,
    MascotPart.PupilLeft,
    MascotPart.PupilRight,
    MascotPart.EyesHappy,
    MascotPart.Mouth,
    MascotPart.Teeth,
)
private val SitParts = listOf(MascotPart.Body) + SkullParts + MascotPart.Book +
    listOf(MascotPart.HandLeft, MascotPart.HandRight)
private val SleepParts = listOf(MascotPart.Splashes) + SitParts + MascotPart.Zzz
private val Behind = listOf(MascotPart.Splashes, MascotPart.Rays, MascotPart.Sparkles)

private val WholeBox = MascotBox(121f, 88f, 776f)
private val SleepBox = MascotBox(114f, 71f, 790f)
private val HeadBox = MascotBox(297f, 128f, 430f)

/** A monster with the page's springs, written into the [state] that draws it on every step. */
internal class Puppet {
    val state = MascotState().apply {
        reachX = 13f
        reachY = 17f
    }

    val lx = Spr(0f, 260f, 0.8f)
    val ly = Spr(0f, 260f, 0.8f)
    val lids = Spr(0f, 900f, 1f)
    val hy = Spr(0f, 260f, 0.62f)
    val hr = Spr(0f, 200f, 0.45f)
    val sq = Spr(1f, 420f, 0.32f)
    val rot = Spr(0f, 120f, 0.28f)
    val eye = Spr(1f, 400f, 0.5f)
    val openLeft = Spr(0f, 300f, 0.9f)
    val openRight = Spr(0f, 300f, 0.9f)

    /** A blink may happen while true: no script is using the eyes. */
    var calm = true
    private var blinking = 0f

    private val springs = listOf(lx, ly, lids, hy, hr, sq, rot, eye, openLeft, openRight)

    val moving: Boolean get() = blinking > 0f || springs.any { !it.resting }

    fun blink() {
        if (!calm) return
        blinking = 0.1f
        lids.t = 1f
    }

    fun step(dt: Float) {
        springs.forEach { it.step(dt) }
        if (blinking > 0f) {
            blinking -= dt
            if (blinking <= 0f && calm) lids.t = 0f
        }
        state.lookX = lx.v
        state.lookY = ly.v
        state.lids = lids.v.coerceIn(0f, 1f)
        state.headY = hy.v
        state.headTurn = hr.v
        state.squash = sq.v
        state.turn = rot.v
        state.eyeSize = eye.v
        state.openLeft = openLeft.v
        state.openRight = openRight.v
    }
}

/** A moment with a stage of its own, [height] tall. */
internal abstract class StageScene(val height: Float) : MonsterScene() {
    protected val script = Runner()

    /** Whoever blinks now and then on this stage. */
    open val blinker: Puppet? get() = null

    /** Poses the still picture, for when nothing may travel. */
    open fun settle() {}

    abstract fun DrawScope.paint(spark: Color)
}

/** Search finds nothing: it checks its book, and it isn't there either. */
internal class NoResultsScene : StageScene(170f) {
    private val m = Puppet()
    private val mark = Spr(0f, 300f, 0.45f)
    private val question = questionMark()

    override val blinker: Puppet get() = m
    override val busy: Boolean get() = script.running || m.moving || !mark.resting

    fun play() {
        m.calm = false
        mark.t = 0f
        script.go(
            sequence {
                m.hy.k = 200f
                m.hy.t = 70f
                m.ly.t = 1f
                m.lx.t = -1f
                yield(0.45f)
                m.lx.t = 1f
                yield(0.45f)
                m.lx.t = -0.6f
                yield(0.3f)
                m.hy.t = 0f
                yield(0.25f)
                m.lx.t = 0f
                m.ly.t = 0f
                m.lids.t = 1f
                yield(0.09f)
                m.lids.t = 0f
                m.hr.t = 11f
                m.eye.t = 1.06f
                mark.t = 1f
                yield(1.6f)
                m.hr.t = 0f
                m.eye.t = 1f
                mark.t = 0f
                m.calm = true
            },
        )
        wake()
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        mark.step(dt)
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        val y = 160f
        drawMonster(m.state, MascotFigure(SitParts), WholeBox, 150f, 136f, y, spark)
        val grow = mark.v.coerceAtLeast(0f)
        if (grow > 0.01f) {
            translate(206f, y - 112f) {
                rotate(12f, Offset.Zero) {
                    scale(grow, grow, Offset.Zero) {
                        // The ink around it keeps lime readable on a light theme.
                        drawPath(question, MascotInkColor, style = Stroke(6f, cap = StrokeCap.Round))
                        drawPath(question, MascotAccent.Lime, style = Stroke(3f, cap = StrokeCap.Round))
                        drawCircle(MascotInkColor, 3.8f, Offset.Zero)
                        drawCircle(MascotAccent.Lime, 2.4f, Offset.Zero)
                    }
                }
            }
        }
    }

    private fun questionMark() = Path().apply {
        moveTo(-7f, -18f)
        cubicTo(-7f, -28f, 8f, -28f, 8f, -19f)
        cubicTo(8f, -13f, 0f, -13f, 0f, -7f)
    }
}

/** No internet: it found the pulled plug. When the network is back it is happy. */
internal class OfflineScene : StageScene(210f) {
    private val m = Puppet()
    private val swing = Spr(0f, 60f, 0.12f)
    private val up = Spr(1f, 160f, 0.55f)
    private val arm = Paw(24f)
    private val cable = Path()

    override val blinker: Puppet get() = m
    override val busy: Boolean get() = script.running || m.moving || !swing.resting || !up.resting

    fun play() {
        script.go(
            sequence {
                m.state.happy = false
                m.calm = false
                up.set(0f)
                up.t = 1f
                swing.u = 260f
                m.lx.t = 1f
                m.ly.t = -0.4f
                yield(0.9f)
                m.lx.t = 0f
                m.ly.t = 0.1f
                m.lids.t = 0.4f
                m.hr.t = 5f
                yield(1.1f)
                m.lids.t = 0f
                m.hr.t = 0f
                m.lx.t = 0.9f
                m.ly.t = -0.3f
                swing.u = -160f
                yield(0.8f)
                m.lx.t = 0f
                m.ly.t = 0f
                m.calm = true
            },
        )
        wake()
    }

    fun backOnline() {
        script.go(
            sequence {
                up.t = 0f
                m.calm = false
                m.ly.t = 1f
                m.lids.t = 0f
                yield(0.3f)
                m.state.happy = true
                m.sq.u = -6f
                yield(1.3f)
                m.state.happy = false
                m.ly.t = 0f
                m.lx.t = 0f
                m.calm = true
            },
        )
        wake()
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        swing.step(dt)
        up.step(dt)
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        // The page's stage, 40 higher.
        translate(0f, -40f) {
            drawMonster(m.state, MascotFigure(listOf(MascotPart.Body) + SkullParts), HeadBox, 128f, 118f, 186f, spark)
            val u = up.v
            val x = mix(196f, 212f, u)
            val y = mix(290f, 120f, u)
            val a = swing.v * 0.5f
            cable.reset()
            cable.moveTo(x, y)
            cable.cubicTo(x + 6, y + 50, x + 50 + a, y + 30, x + 34 + a, y + 80)
            // The page's smooth continuation: the first control point mirrors the last one.
            cable.cubicTo(x + 18 + a, y + 130, x + 70, y + 130, x + 30, y + 190)
            drawPath(cable, Color(0xFF7F877B), style = Stroke(5f, cap = StrokeCap.Round))
            with(arm) { draw(168f, 206f, x, y, dir = 180f + a * 0.3f, open = 0f, bend = 12f) }
            translate(x, y - 14f) {
                rotate(a, Offset.Zero) {
                    val plug = Color(0xFFC9CFC5)
                    drawRoundRect(plug, Offset(-9f, -15f), Size(18f, 20f), CornerRadius(4f))
                    for (pin in floatArrayOf(-5f, 3f)) {
                        drawRoundRect(plug, Offset(pin, -26f), Size(3f, 12f), CornerRadius(1f))
                    }
                }
            }
        }
    }
}

/** A long load: it turns the pages of its book while you wait. */
internal class PagesScene : StageScene(180f) {
    private val m = Puppet()
    private var time = 0f
    private var turning = 0f
    private var lifted = 0f
    private var flat = 1f
    private var page = false
    private val skew = Matrix()

    override val busy: Boolean get() = true

    override fun onStep(dt: Float) {
        time += dt
        val c = time % 1.05f
        val p = (c / 0.42f).coerceIn(0f, 1f)
        val e = p * p * (3 - 2 * p)
        page = p < 1f
        val k = cos(e * PI.toFloat())
        lifted = sin(e * PI.toFloat())
        flat = if (abs(k) < 0.03f) 0.03f else k
        turning = -lifted * 9f * sign(if (k == 0f) 1f else k)
        m.ly.t = 0.9f
        m.lx.t = if (p < 1f) mix(0.9f, -0.9f, e) else mix(-0.9f, 0.9f, ((c - 0.5f) / 0.5f).coerceIn(0f, 1f))
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        val parts = buildList {
            addAll(SitParts - MascotPart.HandLeft - MascotPart.HandRight)
            if (page) add(MascotPart.Page)
            add(MascotPart.HandLeft)
            add(MascotPart.HandRight)
        }
        val turn: DrawTransform.() -> Unit = {
            translate(512f, -lifted * 46f)
            skew.reset()
            skew.values[Matrix.SkewY] = tan(Math.toRadians(turning.toDouble())).toFloat()
            transform(skew)
            scale(flat, 1f, Offset.Zero)
            translate(-512f, 0f)
        }
        drawMonster(
            m.state,
            MascotFigure(parts, moves = mapOf(MascotPart.Page to turn)),
            WholeBox,
            168f,
            136f,
            172f,
            spark,
        )
    }
}

/** The download queue is done: it comes up over the bar with a thumbs up. */
internal class CheerScene : StageScene(270f) {
    private val m = Puppet()
    private val bar = Spr(90f, 240f, 0.8f)
    private val rise = Spr(110f, 240f, 0.55f)
    private val hand = Spr(100f, 260f, 0.5f)
    private val arm = Paw(26f)

    /** How far the bar is below its place, in dp. */
    val barSlide: Float get() = bar.v

    override val busy: Boolean get() = script.running || m.moving || !bar.resting

    fun play() {
        script.go(
            sequence {
                bar.t = 0f
                yield(0.22f)
                rise.t = 26f
                yield(0.16f)
                m.lids.t = 1f
                yield(0.08f)
                m.state.happy = true
                m.lids.t = 0f
                hand.t = 0f
                yield(0.3f)
                m.sq.u = -3f
                yield(1.1f)
                rise.t = 110f
                hand.t = 110f
                yield(0.7f)
                bar.t = 90f
                yield(0.4f)
            },
        )
        wake()
    }

    override fun settle() {
        bar.set(0f)
        rise.set(26f)
        hand.set(0f)
        m.state.happy = true
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        bar.step(dt)
        rise.step(dt)
        hand.step(dt)
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        val top = 204f
        drawMonster(m.state, MascotFigure(SkullParts), HeadBox, 92f, 88f, top + rise.v + bar.v, spark)
        val thumb = top + hand.v + bar.v
        with(arm) { draw(214f, thumb + 70f, 196f, thumb - 26f, dir = 90f, open = -0.05f, bend = 14f, thumb = 1f) }
    }
}

/** The rare big one: it closes the book and hugs it. */
internal class FinishedScene : StageScene(230f) {
    private val m = Puppet()
    private val cover = Spr(1f, 260f, 0.9f)
    private val hug = Spr(0f, 190f, 0.55f)
    private val pop = Spr(1f, 240f, 0.4f)
    private var closed = false

    override val busy: Boolean get() = script.running || m.moving || !hug.resting || !pop.resting

    fun play() {
        closed = false
        m.calm = false
        script.go(
            sequence {
                m.ly.t = 1f
                yield(0.5f)
                m.lids.t = 1f
                yield(0.1f)
                m.lids.t = 0f
                m.ly.t = 0f
                yield(0.25f)
                cover.t = 0.42f
                yield(0.16f)
                closed = true
                hug.t = 1f
                yield(0.2f)
                m.state.happy = true
                m.hy.t = 36f
                pop.u = 6f
                for (i in 0 until 4) {
                    val side = if (i % 2 == 1) -5f else 5f
                    m.rot.t = side
                    m.hr.t = side
                    yield(0.42f)
                }
                m.rot.t = 0f
                m.hr.t = 0f
                yield(0.5f)
                m.state.happy = false
                m.hy.t = 0f
                closed = false
                hug.t = 0f
                cover.t = 1f
                m.calm = true
                yield(0.6f)
            },
        )
        wake()
    }

    override fun settle() {
        closed = true
        hug.set(1f)
        m.state.happy = true
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        cover.step(dt)
        hug.step(dt)
        pop.step(dt)
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        val h = hug.v
        val parts = Behind + SitParts.map { if (it == MascotPart.Book && closed) MascotPart.Closed else it }
        val grown = pop.v
        val burst: DrawTransform.() -> Unit = {
            translate(512f, 480f)
            scale(grown, grown, Offset.Zero)
            translate(-512f, -480f)
        }
        val moves = buildMap<MascotPart, DrawTransform.() -> Unit> {
            put(MascotPart.Book) {
                translate(512f, 0f)
                scale(cover.v, 1f, Offset.Zero)
                translate(-512f, 0f)
            }
            put(MascotPart.Closed) {
                translate(512f, 612f)
                scale(mix(0.8f, 1f, h), mix(0.8f, 1f, h), Offset.Zero)
                rotate(-7f * h, Offset.Zero)
                translate(-512f, -612f)
            }
            put(MascotPart.HandLeft) {
                translate(165f * h, 20f * h)
                rotate(-14f * h, Offset(260f, 590f))
            }
            put(MascotPart.HandRight) {
                translate(-165f * h, 40f * h)
                rotate(14f * h, Offset(760f, 590f))
            }
            Behind.forEach { put(it, burst) }
        }
        drawMonster(m.state, MascotFigure(parts, moves = moves), WholeBox, 178f, 136f, 226f, spark)
    }
}

/** Late at night on More: asleep and breathing. A tap opens one eye, then it sleeps again. */
internal class SleeperScene : StageScene(270f) {
    private val m = Puppet()
    private val zzz = Spr(1f, 120f, 1f)
    private var time = 0f

    init {
        m.calm = false
        m.lids.set(1f)
        m.hr.set(-6f)
        m.step(0f)
    }

    override val busy: Boolean get() = true

    fun tap() {
        m.openLeft.t = 0f
        script.go(
            sequence {
                m.sq.u = -3f
                m.openRight.t = 1f
                zzz.t = 0f
                m.hr.t = 0f
                m.lx.t = 0f
                yield(0.7f)
                m.lx.t = -1f
                yield(0.4f)
                m.lx.t = 0.2f
                yield(0.7f)
                m.openRight.t = 0.5f
                yield(0.4f)
                m.openRight.t = 0f
                m.hr.t = -6f
                yield(0.4f)
                zzz.t = 1f
            },
        )
        wake()
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        time += dt
        zzz.step(dt)
        m.step(dt)
        if (!script.running) m.state.squash = 1f + sin(time * 1.9f) * 0.012f
    }

    override fun DrawScope.paint(spark: Color) {
        val drift: DrawTransform.() -> Unit = { translate(sin(time * 1.3f) * 8f, sin(time * 2f) * 10f - 6f) }
        val alpha = (zzz.v * (0.55f + 0.45f * sin(time * 2f))).coerceIn(0f, 1f)
        val figure = MascotFigure(
            SleepParts,
            moves = mapOf(MascotPart.Zzz to drift),
            alphas = mapOf(MascotPart.Zzz to alpha),
        )
        drawMonster(m.state, figure, SleepBox, 160f, 136f, 214f, spark)
    }
}

/**
 * rawr: it jumps at you, then feels silly. [reach] is how far below the stage the screen goes, so the
 * arms come from off screen.
 */
internal class RawrScene : StageScene(270f) {
    private val m = Puppet()
    private val grow = Spr(0.25f, 300f, 0.5f)
    private val y = Spr(420f, 260f, 0.62f)
    val wash = Spr(0f, 200f, 1f)
    private val claws = Spr(420f, 240f, 0.6f)
    private val shake = Spr(0f, 60f, 1f)
    private val left = Paw(40f)
    private val right = Paw(40f)
    private var time = 0f
    var reach = 0f
    var done = false
        private set

    override val busy: Boolean get() = !done

    fun play() {
        done = false
        m.calm = false
        script.go(
            sequence {
                grow.set(0.35f)
                y.set(420f + reach)
                claws.set(420f + reach)
                wash.t = 1f
                yield(0.12f)
                grow.t = 1f
                y.t = 262f
                claws.t = 62f
                m.eye.t = 1.15f
                m.sq.u = 5f
                shake.set(1f)
                yield(0.75f)
                shake.t = 0f
                yield(0.35f)
                m.eye.t = 1f
                m.lids.t = 1f
                yield(0.09f)
                m.lids.t = 0f
                m.lx.t = -1f
                yield(0.4f)
                m.lx.t = 1f
                yield(0.35f)
                m.lx.t = 0f
                claws.t = 420f + reach
                grow.t = 0.62f
                y.t = 226f
                m.state.happy = true
                yield(1.2f)
                y.t = 440f + reach
                yield(0.25f)
                wash.t = 0f
                yield(0.4f)
                done = true
            },
        )
        wake()
    }

    override fun settle() {
        wash.set(1f)
        grow.set(0.62f)
        y.set(226f)
        claws.set(62f)
    }

    override fun onStep(dt: Float) {
        time += dt
        script.step(dt)
        listOf(grow, y, wash, claws, shake).forEach { it.step(dt) }
        m.step(dt)
    }

    override fun DrawScope.paint(spark: Color) {
        val q = if (shake.v > 0.02f) shake.v * 3f else 0f
        val dx = sin(time * 71f) * q
        val dy = cos(time * 57f) * q
        drawMonster(
            m.state,
            MascotFigure(SkullParts),
            HeadBox,
            230f,
            136f + dx,
            y.v + dy,
            spark,
            grow = grow.v.coerceAtLeast(0.05f),
        )
        val c = claws.v
        val shoulder = 300f + c + reach
        with(left) { draw(-10f, shoulder, 30f + dx, c + 10f, dir = 172f, open = 1.1f, bend = -8f) }
        with(right) { draw(282f, shoulder, 242f + dx, c + 10f, dir = 188f, open = 1.1f, bend = 8f) }
    }
}
