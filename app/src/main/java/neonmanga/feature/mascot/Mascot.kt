package neonmanga.feature.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private const val PUPIL_REACH_X = 11f
private const val PUPIL_REACH_Y = 9f
private const val LIDS_SHUT = 0.85f
private const val LID_RIM = 8f

private val Behind = setOf(MascotPart.Splashes, MascotPart.Rays, MascotPart.Sparkles)
private val Pupils = setOf(MascotPart.PupilLeft, MascotPart.PupilRight)
private val Eyes = listOf(MascotPart.EyeLeft, MascotPart.EyeRight)

private val paths: Map<MascotShape, Path> by lazy {
    MascotPart.entries.flatMap { it.shapes }.associateWith { PathParser().parsePathString(it.path).toPath() }
}

/**
 * The Neon Hub mascot, drawn from vector parts so it is sharp at any size. It fills a square
 * centred in [modifier]'s bounds. The art is generated from `art/mascot`; see its README.
 *
 * @param accent the splash colour, see [MascotAccent].
 * @param spark rays and stars. By default ink on a light theme and paper on a dark one.
 * [MascotPose.Mono] ignores both and draws in the current content colour.
 */
@Composable
fun Mascot(
    pose: MascotPose = MascotPose.Reading,
    state: MascotState = rememberMascotState(),
    modifier: Modifier = Modifier,
    accent: Color = MascotAccent.Lime,
    spark: Color = Color.Unspecified,
    contentDescription: String? = null,
) {
    val mono = if (pose == MascotPose.Mono) LocalContentColor.current else null
    val sparkColor = when {
        spark != Color.Unspecified -> spark
        MaterialTheme.colorScheme.background.luminance() > 0.5f -> MascotInkColor
        else -> MascotPaperColor
    }
    Canvas(
        modifier = modifier
            .then(
                if (contentDescription == null) {
                    Modifier
                } else {
                    Modifier.semantics { this.contentDescription = contentDescription }
                },
            )
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f)
                rotationZ = state.swingAngle
                translationY = -state.lift * size.height
                // Holes are cut out of the mascot alone, not out of what is behind it.
                if (mono != null) compositingStrategy = CompositingStrategy.Offscreen
            },
    ) {
        val scale = size.minDimension / pose.side
        withTransform({
            translate((size.width - size.minDimension) / 2, (size.height - size.minDimension) / 2)
            scale(scale, scale, Offset.Zero)
            translate(-pose.left, -pose.top)
        }) {
            drawMascot(pose, state, MascotBrush(accent, sparkColor, mono))
        }
    }
}

private class MascotBrush(val accent: Color, val spark: Color, val mono: Color?) {
    fun color(color: MascotColor) = mono ?: when (color) {
        MascotColor.Ink -> MascotInkColor
        MascotColor.Paper -> MascotPaperColor
        MascotColor.Accent -> accent
        MascotColor.Spark -> spark
    }

    fun blend(color: MascotColor) =
        if (mono != null && color == MascotColor.Paper) BlendMode.Clear else BlendMode.SrcOver
}

private fun DrawScope.drawMascot(pose: MascotPose, state: MascotState, brush: MascotBrush) {
    pose.parts.filter { it in Behind }.forEach { drawPart(it, pose, brush) }
    // The white edge goes under every part, so overlapping parts share one outline.
    if (brush.mono == null) {
        val edge = Stroke(width = MASCOT_OUTLINE_WIDTH, join = StrokeJoin.Round)
        pose.parts.forEach { part ->
            turned(part, pose) {
                part.shapes.filter { it.edge }.forEach {
                    drawPath(paths.getValue(it), MascotPaperColor, style = edge)
                }
            }
        }
    }
    pose.parts.filterNot { it in Behind }.forEach { part ->
        if (part in Pupils) {
            // The move is outside the pose's turn, so left stays screen left even upside down.
            withTransform({
                translate(state.lookX * PUPIL_REACH_X, state.lookY * PUPIL_REACH_Y)
            }) { drawPart(part, pose, brush) }
        } else {
            drawPart(part, pose, brush)
        }
        if (part == MascotPart.PupilRight) drawLids(pose, state.lids, brush)
    }
}

private fun DrawScope.drawLids(pose: MascotPose, closed: Float, brush: MascotBrush) {
    if (closed <= 0f) return
    Eyes.forEach { eye ->
        turned(eye, pose) {
            val outline = paths.getValue(eye.shapes.first())
            val bounds = outline.getBounds()
            // A little wider than the eye, so no white rim survives.
            clipPath(outline) {
                drawRect(
                    brush.color(MascotColor.Ink),
                    topLeft = Offset(bounds.left - 2f, bounds.top - 2f),
                    size = Size(bounds.width + 4f, (bounds.height + 4f) * closed),
                )
            }
            // The clip leaves a hairline of the white eye around its rim.
            if (closed >= 1f) drawPath(outline, brush.color(MascotColor.Ink), style = Stroke(width = LID_RIM))
        }
    }
    if (closed > LIDS_SHUT) drawPart(MascotPart.Eyelids, pose, brush)
}

private fun DrawScope.drawPart(part: MascotPart, pose: MascotPose, brush: MascotBrush) {
    turned(part, pose) {
        part.shapes.forEach { shape ->
            val style = if (shape.stroke > 0f) {
                Stroke(width = shape.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            } else {
                Fill
            }
            drawPath(
                paths.getValue(shape),
                brush.color(shape.color),
                style = style,
                blendMode = brush.blend(shape.color),
            )
        }
    }
}

private fun DrawScope.turned(part: MascotPart, pose: MascotPose, draw: DrawScope.() -> Unit) {
    if (part !in pose.turned) return draw()
    withTransform({ rotate(pose.turn, Offset(pose.turnX, pose.turnY)) }) { draw() }
}

@Preview
@Composable
private fun MascotPosesPreview() {
    Column(Modifier.background(Color.Gray)) {
        MascotPose.entries.chunked(3).forEach { row ->
            Row { row.forEach { Mascot(pose = it, modifier = Modifier.size(120.dp)) } }
        }
        Row {
            listOf(MascotAccent.MidnightMonster, MascotAccent.Gold).forEach {
                Mascot(modifier = Modifier.size(120.dp), accent = it)
            }
        }
    }
}
