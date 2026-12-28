package neonmanga.feature.mascot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/**
 * The monster that brings the what's new card up and waves over it. Everything is placed from the
 * card's resting top edge and the middle of the screen, in dp.
 */
internal class WhatsNewScene : MonsterScene() {
    private val script = Runner()
    private val m = Puppet()
    private val card = Spr(280f, 210f, 0.78f)
    private val rise = Spr(170f, 230f, 0.6f)
    private val shade = Spr(0f, 120f, 1f)
    private val wave = Spr(0f, 230f, 0.62f)
    private val wrist = Spr(0f, 190f, 0.45f)
    private val gripLeft = Spr(0f, 500f, 0.7f)
    private val gripRight = Spr(0f, 500f, 0.7f)
    private val arm = Paw(28f)
    private val finger = Path()

    /** How far below its place the card starts and leaves to. */
    var away = 280f

    var gone = false
        private set

    /** How far below its place the card is. */
    val cardSlide: Float get() = card.v.coerceAtLeast(-6f)

    val dim: Float get() = shade.v.coerceIn(0f, 1f)

    private var leaving = false

    override val busy: Boolean
        get() = !gone && (script.running || m.moving || !card.resting || !shade.resting)

    fun hello() {
        m.calm = false
        card.set(away)
        script.go(
            sequence {
                shade.t = 0.55f
                card.t = 0f
                yield(0.28f)
                gripLeft.t = 1f
                yield(0.08f)
                rise.t = 70f
                m.lx.t = -0.8f
                yield(0.3f)
                m.lx.t = 0.6f
                yield(0.22f)
                m.lx.t = 0f
                m.lids.t = 1f
                yield(0.09f)
                m.lids.t = 0f
                rise.t = 22f
                yield(0.2f)
                m.state.happy = true
                wave.t = 1f
                m.hr.t = -4f
                yield(0.22f)
                for (angle in floatArrayOf(26f, -14f, 24f, -12f, 8f)) {
                    wrist.t = angle
                    yield(0.17f)
                }
                wave.t = 0f
                yield(0.16f)
                gripRight.t = 1f
                m.hr.t = 0f
                yield(0.15f)
                m.state.happy = false
                m.ly.t = 0.9f
                yield(1.2f)
                m.ly.t = 0f
                m.calm = true
            },
        )
        wake()
    }

    fun blink() {
        m.blink()
        wake()
    }

    fun bye() {
        if (leaving) return
        leaving = true
        m.calm = false
        script.go(
            sequence {
                m.state.happy = true
                m.sq.u = -3f
                yield(0.34f)
                m.state.happy = false
                m.lids.t = 0f
                m.ly.t = 0.6f
                wave.t = 0f
                rise.t = 170f
                yield(0.12f)
                card.t = away + 10f
                gripLeft.t = 0f
                gripRight.t = 0f
                shade.t = 0f
                yield(0.5f)
                gone = true
            },
        )
        wake()
    }

    override fun onStep(dt: Float) {
        script.step(dt)
        listOf(card, rise, shade, wave, wrist, gripLeft, gripRight).forEach { it.step(dt) }
        m.step(dt)
    }

    private val visible: Boolean get() = cardSlide < away - 5f

    /** Behind the card: the head and the waving arm. */
    fun DrawScope.paintBehind(top: Float, spark: Color) {
        if (!visible) return
        val centre = size.width / density / 2
        val t = top + cardSlide
        drawMonster(m.state, MascotFigure(Skull), Box, 172f, centre - 8f, t + rise.v, spark)
        val w = wave.v
        if (w > 0.04f) {
            with(arm) {
                draw(
                    centre + 70f,
                    t + 24f,
                    mix(centre + 74f, centre + 90f + wrist.v * 0.5f, w),
                    t + mix(50f, -62f, w),
                    dir = 180f + wrist.v * w,
                    open = 1f,
                    bend = 10f * w,
                )
            }
        }
    }

    /** In front of the card: the fingers holding its top edge. */
    fun DrawScope.paintFront(top: Float) {
        if (!visible) return
        val centre = size.width / density / 2
        val t = top + cardSlide
        grip(centre - 90f, t + 2f, gripLeft.v)
        grip(centre + 76f, t + 2f, gripRight.v)
    }

    private fun DrawScope.grip(x: Float, y: Float, grown: Float) {
        if (grown <= 0.05f) return
        translate(x, y) {
            scale(1f, grown.coerceAtMost(1.2f), Offset.Zero) {
                for ((colour, width) in listOf(MascotPaperColor to 17f, MascotInkColor to 12f)) {
                    for (k in -1..1) {
                        val end = if (k != 0) 9f else 11f
                        drawLine(colour, Offset(k * 12f, -3f), Offset(k * 12f, end), width, StrokeCap.Round)
                    }
                }
                for (k in floatArrayOf(-6f, 6f)) {
                    finger.reset()
                    finger.moveTo(k, 2f)
                    finger.lineTo(k, 10f)
                    drawPath(finger, MascotPaperColor, style = Stroke(1.4f, cap = StrokeCap.Round))
                }
            }
        }
    }

    private companion object {
        val Box = MascotBox(297f, 128f, 430f)
        val Skull = listOf(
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
    }
}
