package eu.kanade.presentation.easteregg

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import eu.kanade.tachiyomi.R

private const val ART_WIDTH = 156f
private val WHITE = Color(0xFFFAFAF5)

/**
 * The drawing of the peeking head, upside down, apart from how [MascotPeek] moves it.
 * [look] is -1 to 1 for the pupils, [lids] 0 (open) to 1 (closed). Both are read while drawing.
 */
@Composable
fun PeekingMascot(look: () -> Float, lids: () -> Float, modifier: Modifier = Modifier) {
    // The art is drawn upright and turned over as one.
    Box(modifier = modifier.graphicsLayer { rotationZ = 180f }) {
        Image(
            painter = painterResource(R.drawable.ic_neonhub_peek_head),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Centre and radii in art units, then the pupil's resting centre.
            eye(Offset(63.2f, 60.6f), 12.5f, 15.5f, Offset(67.6f, 61.4f), look(), lids())
            eye(Offset(91f, 59.5f), 14f, 17.5f, Offset(86f, 61f), look(), lids())
        }
    }
}

private fun DrawScope.eye(center: Offset, rx: Float, ry: Float, rest: Offset, gaze: Float, closed: Float) {
    val unit = size.width / ART_WIDTH
    fun oval(at: Offset, radiusX: Float, radiusY: Float, color: Color) = drawOval(
        color = color,
        topLeft = Offset((at.x - radiusX) * unit, (at.y - radiusY) * unit),
        size = Size(radiusX * 2 * unit, radiusY * 2 * unit),
    )

    val side = if (gaze < 0f) -6f else 6f
    val amount = if (gaze < 0f) -gaze else gaze
    val pupil = Offset(rest.x + (center.x + side - rest.x) * amount, rest.y)

    oval(center, rx, ry, WHITE)
    oval(pupil, 5f, 6.8f, Color.Black)
    if (closed <= 0f) return

    // The lid comes down over the eye.
    clipRect(bottom = (center.y - ry + 2 * ry * closed) * unit) {
        oval(center, rx + 0.5f, ry + 0.5f, Color.Black)
    }
    if (closed > 0.8f) {
        drawArc(
            color = WHITE,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset((center.x - rx) * unit, (center.y - ry / 2) * unit),
            size = Size(rx * 2 * unit, ry * unit),
            style = Stroke(width = 4f * unit, cap = StrokeCap.Round),
        )
    }
}
