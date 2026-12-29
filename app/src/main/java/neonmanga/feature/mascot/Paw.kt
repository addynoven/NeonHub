package neonmanga.feature.mascot

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

private const val EDGE = 5f

/**
 * The monster's arm and paw: round and black with a white edge, like its hands. One per arm on
 * screen; it reuses its paths, so drawing it every frame allocates next to nothing.
 *
 * @param width how thick the paw is, in the units it is drawn in.
 */
internal class Paw(private val width: Float) {
    private val strokes by lazy { List(6) { Path() } }
    private val widths = FloatArray(6)
    private val nail by lazy { Path() }

    /**
     * From the shoulder ([ax], [ay]) to the palm ([x], [y]).
     *
     * @param dir where the fingers point, in degrees; 0 is down.
     * @param open 0 is a fist, 1 is spread.
     * @param bend how far the middle of the arm bows sideways.
     * @param thumb 1 sticks the thumb out.
     */
    fun DrawScope.draw(
        ax: Float,
        ay: Float,
        x: Float,
        y: Float,
        dir: Float = 0f,
        open: Float = 1f,
        bend: Float = 0f,
        thumb: Float = 0f,
    ) {
        val w = width
        val radians = Math.toRadians(dir.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        fun turnedX(px: Float, py: Float) = x + px * c - py * s
        fun turnedY(px: Float, py: Float) = y + px * s + py * c
        fun Path.from(px: Float, py: Float) = moveTo(turnedX(px, py), turnedY(px, py))
        fun Path.to(px: Float, py: Float) = lineTo(turnedX(px, py), turnedY(px, py))

        strokes.forEach { it.reset() }
        // The arm
        strokes[0].moveTo(ax, ay)
        strokes[0].quadraticTo((ax + x) / 2 + bend, (ay + y) / 2, x, y)
        widths[0] = w * 0.86f
        // The palm
        strokes[1].from(-w * 0.14f, w * 0.1f)
        strokes[1].to(w * 0.14f, w * 0.1f)
        widths[1] = w * 1.2f
        // Three fingers
        val o = open.coerceIn(-0.1f, 1.15f)
        val length = mix(w * 0.5f, w * 0.72f, o)
        for (k in 0..2) {
            val side = k - 1f
            val spread = side * mix(0.08f, 0.42f, o)
            val sx = side * w * 0.4f
            val sy = w * 0.24f
            val long = length * if (side != 0f) 0.92f else 1.05f
            val tx = sx + sin(spread) * long * (o * 0.9f + 0.1f) - side * (1 - o) * w * 0.06f
            val ty = sy + cos(spread) * long
            val bx = sx + sin(spread) * long * 0.6f
            val by = sy + long * 0.55f
            strokes[2 + k].from(sx, sy)
            strokes[2 + k].quadraticTo(turnedX(bx, by), turnedY(bx, by), turnedX(tx, ty), turnedY(tx, ty))
            widths[2 + k] = w * 0.52f
        }
        // The thumb
        val ta = mix(mix(0.35f, 1.15f, o), 1.6f, thumb)
        val tl = mix(mix(w * 0.3f, w * 0.48f, o), w * 0.95f, thumb)
        strokes[5].from(-w * 0.42f, 0f)
        strokes[5].to(-w * 0.42f - sin(ta) * tl, cos(ta) * tl)
        widths[5] = w * 0.48f

        strokes.forEachIndexed { i, path ->
            drawPath(path, MascotPaperColor, style = Stroke(widths[i] + EDGE, cap = StrokeCap.Round))
        }
        strokes.forEachIndexed { i, path ->
            drawPath(path, MascotInkColor, style = Stroke(widths[i], cap = StrokeCap.Round))
        }
        // Claws show on a fist only
        val claws = (1.3f - o * 1.6f).coerceIn(0f, 1f)
        if (claws > 0f) {
            nail.reset()
            for (side in intArrayOf(-1, 1)) {
                nail.from(side * w * 0.2f, w * 0.62f)
                nail.to(side * w * 0.2f, w * mix(1.05f, 0.74f, o))
            }
            drawPath(nail, MascotPaperColor, alpha = claws, style = Stroke(1.6f, cap = StrokeCap.Round))
        }
    }
}
