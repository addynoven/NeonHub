package neonmanga.feature.mascot

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import tachiyomi.core.common.preference.Preference
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// The approved page's numbers, in dp measured from the top of the content.
private const val TRIGGER = 72f
private const val SLOP = 8f
private const val HEAD_UP = -138f
private const val HEAD_DOWN = -28f
private const val HEAD_SIZE = 140f
private const val LOGO_BOTTOM = 128f
private const val HIGHEST = -34f
private const val STILL_MS = 1.5f

private val HeadBox = MascotBox(297f, 128f, 430f)
private val HeadFigure = MascotFigure(
    listOf(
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
    ),
)

/** What happens on the More screen: the pull down, its rare sibling, and the pokes. */
class PeekScene internal constructor(
    private val pulls: Preference<Int>,
    private val lastRare: Preference<Boolean>,
    private val roll: () -> Float,
) : MonsterScene() {
    private enum class Mode { Idle, Follow, Pull, Snap, Peek, Still }

    private var mode = Mode.Idle
    private val script = Runner()
    private val pokes = PokeCycle()

    /** The monster in the logo's place. */
    val logo = MascotState().apply {
        reachX = 13f
        reachY = 17f
    }
    private val head = MascotState().apply {
        reachX = 13f
        reachY = 17f
    }

    var still = false
    var onDrop: () -> Unit = {}

    // The logo monster
    private val lx = Spr(0f, 260f, 0.8f)
    private val ly = Spr(0f, 260f, 0.8f)
    private val lids = Spr(0f, 900f, 1f)
    private val hy = Spr(0f, 260f, 0.62f)
    private val hr = Spr(0f, 200f, 0.45f)
    private val sq = Spr(1f, 420f, 0.32f)
    private val rot = Spr(0f, 120f, 0.28f)
    private val eye = Spr(1f, 400f, 0.5f)
    private val hop = Spr(0f, 330f, 0.42f)

    // The head from above
    private val headX = Spr(0f, 260f, 0.8f)
    private val headLids = Spr(0f, 900f, 1f)
    private val headRot = Spr(0f, 120f, 0.28f)
    private val drop = Spr(0f, 300f, 0.5f)
    private val pull = Spr(0f, 300f, 0.8f)

    private var raw = 0f
    private var held = false
    private var cling = 0f
    private var calm = true
    private var blinking = 0f
    private var stillFor = 0f

    /** How far the list sits below its place, in dp. */
    val slide: Float get() = pull.v.coerceAtLeast(0f)

    private val springs = listOf(lx, ly, lids, hy, hr, sq, rot, eye, hop, headX, headLids, headRot, drop, pull)

    override val busy: Boolean
        get() = mode != Mode.Idle || script.running || blinking > 0f || cling > 0.002f || springs.any { !it.resting }

    private fun rest() {
        logo.happy = false
        lids.t = 0f
        lx.t = 0f
        ly.t = 0f
        hy.t = 0f
        hr.t = 0f
        eye.t = 1f
        calm = true
    }

    fun blink() {
        if (!calm) return
        blinking = 0.1f
        lids.t = 1f
        wake()
    }

    /** A drag past the top, in dp. Returns whether it was used. */
    fun drag(delta: Float): Boolean {
        if (mode == Mode.Snap || mode == Mode.Peek || mode == Mode.Still) return false
        if (raw <= 0f && delta <= 0f) return false
        raw = (raw + delta).coerceAtLeast(0f)
        if (mode == Mode.Idle && raw > SLOP) begin()
        if (mode == Mode.Follow || mode == Mode.Pull) {
            pull.set(resist(raw - SLOP))
            if (mode == Mode.Follow && pull.v > TRIGGER) fall()
        }
        wake()
        return true
    }

    private fun begin() {
        script.stop()
        rest()
        calm = false
        val rare = !still && isRarePull(pulls.get(), lastRare.get(), roll())
        mode = if (rare) Mode.Pull else Mode.Follow
    }

    private fun count(rare: Boolean) {
        pulls.set(pulls.get() + 1)
        lastRare.set(rare)
        onDrop()
    }

    private fun fall() {
        count(rare = false)
        if (still) {
            mode = Mode.Still
            pull.set(0f)
            drop.set(1f)
            stillFor = STILL_MS
        } else {
            mode = Mode.Peek
            script.go(peeking())
        }
    }

    /** The finger let go. Returns whether this pull was ours. */
    fun release(): Boolean {
        val ours = raw > SLOP
        raw = 0f
        when (mode) {
            Mode.Follow -> {
                mode = Mode.Idle
                rest()
                drop.k = 500f
                drop.z = 0.6f
                drop.t = 0f
                pull.k = 300f
                pull.z = 0.8f
                pull.t = 0f
                if (still) {
                    drop.set(0f)
                    pull.set(0f)
                }
            }

            Mode.Pull -> if (pull.v > TRIGGER) {
                count(rare = true)
                mode = Mode.Snap
                script.go(snapping())
            } else {
                mode = Mode.Idle
                held = false
                rest()
                sq.t = 1f
                pull.k = 300f
                pull.z = 0.6f
                pull.t = 0f
            }

            else -> Unit
        }
        wake()
        return ours
    }

    /** @param atX where the finger is, from the middle of the logo, 1 being a look all the way over. */
    fun poke(atX: Float, atY: Float, nowMs: Long) {
        if (mode != Mode.Idle) return
        val reaction = pokes.next(nowMs)
        if (still) return
        script.go(poked(atX, atY, reaction))
        wake()
    }

    private fun poked(atX: Float, atY: Float, reaction: Int) = sequence {
        val side = if (atX < 0f) 1f else -1f
        sq.u = -7f
        rot.u = side * 70f
        rest()
        calm = false
        when (reaction) {
            // Looks at the finger and blinks
            0 -> {
                eye.t = 1.12f
                lx.t = atX.coerceIn(-1f, 1f)
                ly.t = atY.coerceIn(-1f, 1f)
                yield(0.45f)
                lids.t = 1f
                yield(0.09f)
                lids.t = 0f
                yield(0.7f)
            }

            // Giggles
            1 -> {
                logo.happy = true
                for (i in 0 until 5) {
                    sq.u = if (i % 2 == 1) 2.4f else -2.4f
                    hr.t = if (i % 2 == 1) 4f else -4f
                    yield(0.13f)
                }
                yield(0.5f)
            }

            // Gives a flat look
            2 -> {
                lids.t = 0.46f
                lx.t = side
                hr.t = side * 5f
                yield(1.3f)
            }

            // Ducks behind the book and peeks out
            else -> {
                lids.t = 1f
                hy.k = 420f
                hy.t = 205f
                yield(0.8f)
                lids.t = 0.1f
                hy.k = 140f
                hy.t = 128f
                ly.t = -0.2f
                yield(0.35f)
                lx.t = -1f
                yield(0.4f)
                lx.t = 1f
                yield(0.45f)
                lids.t = 1f
                yield(0.09f)
                lids.t = 0f
                hy.k = 260f
                yield(0.2f)
            }
        }
        rest()
    }

    private fun peeking() = sequence {
        calm = false
        pull.k = 170f
        pull.z = 0.8f
        pull.t = 108f
        drop.k = 300f
        drop.z = 0.5f
        drop.t = 1f
        headX.k = 420f
        ly.t = -1f
        yield(0.15f)
        headRot.u = 70f
        yield(0.1f)
        hop.u = -190f
        eye.t = 1.1f
        yield(0.25f)
        headX.t = 1f
        yield(0.43f)
        headX.t = -1f
        yield(0.51f)
        headX.t = 0f
        yield(0.38f)
        headLids.t = 1f
        yield(0.09f)
        headLids.t = 0f
        yield(0.55f)
        drop.t = 1.1f
        yield(0.16f)
        drop.k = 420f
        drop.z = 1f
        drop.t = 0f
        yield(0.1f)
        pull.k = 220f
        pull.z = 0.85f
        pull.t = 0f
        eye.t = 1f
        yield(0.45f)
        rest()
        mode = Mode.Idle
    }

    private fun snapping() = sequence {
        pull.k = 420f
        pull.z = 0.75f
        pull.t = 0f
        held = true
        sq.t = 1f
        yield(0.09f)
        held = false
        hop.u = -560f
        lids.t = 1f
        yield(0.13f)
        sq.u = -13f
        yield(0.22f)
        rot.u = 150f
        lids.t = 0.35f
        lx.t = 1f
        for (i in 0 until 4) {
            lx.t = cos(i * 1.6f)
            ly.t = sin(i * 1.6f)
            yield(0.15f)
        }
        lx.t = 0f
        ly.t = 0f
        lids.t = 1f
        yield(0.1f)
        lids.t = 0.46f
        ly.t = 1f
        yield(0.8f)
        lids.t = 1f
        yield(0.09f)
        rest()
        mode = Mode.Idle
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        drop.step(dt)
        headX.step(dt)
        headLids.step(dt)
        headRot.step(dt)
        pull.step(dt)
        hop.step(dt)
        rot.t = 0f
        when (mode) {
            Mode.Follow -> if (!still) {
                val p = (pull.v / TRIGGER).coerceIn(0f, 1f)
                drop.set(0.5f * (1 - (1 - p) * (1 - p)))
                ly.t = -1f
            }

            Mode.Pull -> {
                val p = (pull.v / TRIGGER).coerceIn(0f, 1.6f)
                held = pull.v > 10f
                eye.t = 1f + 0.13f * minOf(p, 1f)
                ly.t = if (held) -1f else 0f
                lx.t = if (held) 0.7f else 0f
                sq.t = 1f + 0.16f * minOf(p, 1.4f)
                rot.t = -4f * minOf(p, 1.2f)
            }

            Mode.Still -> {
                stillFor -= dt
                if (stillFor <= 0f) {
                    drop.set(0f)
                    rest()
                    mode = Mode.Idle
                }
            }

            else -> Unit
        }
        cling += ((if (held) 1f else 0f) - cling) * (1 - exp(-dt * 14))
        if (blinking > 0f) {
            blinking -= dt
            if (blinking <= 0f && calm) lids.t = 0f
        }
        listOf(lx, ly, lids, hy, hr, sq, rot, eye).forEach { it.step(dt) }

        logo.lookX = lx.v
        logo.lookY = ly.v
        logo.lids = lids.v.coerceIn(0f, 1f)
        logo.headY = hy.v
        logo.headTurn = hr.v
        logo.squash = sq.v
        logo.turn = rot.v
        logo.eyeSize = eye.v
        logo.rightHandAway = held
        val d = slide
        logo.dropY = maxOf(mix(d, d * 0.1f - 9f, cling) + minOf(hop.v, 26f), HIGHEST) - d
        head.lookX = headX.v
        head.lids = headLids.v.coerceIn(0f, 1f)
        head.turn = 180f + headRot.v
    }

    private val paw = Paw(15f)

    internal fun draw(scope: DrawScope, top: Float, spark: Color) = with(scope) {
        val centre = size.width / density / 2
        if (drop.v > 0.01f) {
            drawMonster(head, HeadFigure, HeadBox, HEAD_SIZE, centre, top + mix(HEAD_UP, HEAD_DOWN, drop.v), spark)
        }
        if (held) {
            val bottom = top + LOGO_BOTTOM + slide + logo.dropY
            with(paw) {
                draw(
                    ax = centre + 26f,
                    ay = bottom - 44f,
                    x = centre + 35f,
                    y = top + 14f,
                    dir = 180f,
                    open = 0.12f,
                    bend = 7f,
                )
            }
        }
    }
}

internal fun DrawScope.drawPeekScene(scene: PeekScene, top: Float, spark: Color) = scene.draw(this, top, spark)
