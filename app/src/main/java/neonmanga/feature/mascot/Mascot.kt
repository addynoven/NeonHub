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
import androidx.compose.ui.graphics.drawscope.DrawTransform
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
import kotlin.math.sqrt

private const val LID_RIM = 8f

// The page's lid: it falls this far from just above each eye.
private const val LID_DROP = 100f
private const val LID_LEFT_TOP = 278f
private const val LID_RIGHT_TOP = 270f
private const val LASH_FROM = 0.85f
private const val RIM_FROM = 0.96f

private val Head = setOf(
    MascotPart.HornLeft,
    MascotPart.HornRight,
    MascotPart.Head,
    MascotPart.Cheeks,
    MascotPart.EyeLeft,
    MascotPart.EyeRight,
    MascotPart.PupilLeft,
    MascotPart.PupilRight,
    MascotPart.EyesHappy,
    MascotPart.Eyelids,
    MascotPart.Mouth,
    MascotPart.Teeth,
)
private val Behind = setOf(MascotPart.Splashes, MascotPart.Rays, MascotPart.Sparkles)
private val Pupils = setOf(MascotPart.PupilLeft, MascotPart.PupilRight)
private val Eyes = listOf(MascotPart.EyeLeft, MascotPart.EyeRight)
private val EyeParts = setOf(
    MascotPart.EyeLeft,
    MascotPart.EyeRight,
    MascotPart.PupilLeft,
    MascotPart.PupilRight,
)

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
                translationY = -state.lift * size.height + state.dropY.dp.toPx()
                // Holes are cut out of the mascot alone, not out of what is behind it.
                if (mono != null) compositingStrategy = CompositingStrategy.Offscreen
            },
    ) {
        val side = size.minDimension
        // Turns and squashes around its feet, as the approved page does.
        val feet = Offset(size.width / 2, (size.height + side) / 2)
        val scale = side / pose.side
        withTransform({
            rotate(state.turn, feet)
            scale(1f / sqrt(state.squash), state.squash, feet)
            translate((size.width - side) / 2, (size.height - side) / 2)
            scale(scale, scale, Offset.Zero)
            translate(-pose.left, -pose.top)
        }) {
            drawMascot(MascotFigure(pose.parts, pose), state, MascotBrush(accent, sparkColor, mono))
        }
    }
}

/** The square of the art a figure stands in; its bottom centre is where the figure is placed. */
internal class MascotBox(val left: Float, val top: Float, val side: Float)

/** Which parts to draw, and what a script does to some of them. */
internal class MascotFigure(
    val parts: List<MascotPart>,
    val pose: MascotPose? = null,
    val moves: Map<MascotPart, DrawTransform.() -> Unit> = emptyMap(),
    val alphas: Map<MascotPart, Float> = emptyMap(),
)

/**
 * One monster of a moment, placed like on the approved page: its [box] is [size] wide with its bottom
 * centre at ([x], [y]), turned and squashed around that point. All in the current units.
 */
internal fun DrawScope.drawMonster(
    state: MascotState,
    figure: MascotFigure,
    box: MascotBox,
    size: Float,
    x: Float,
    y: Float,
    spark: Color,
    accent: Color = MascotAccent.Lime,
    grow: Float = 1f,
) {
    val scale = size / box.side
    withTransform({
        translate(x, y)
        rotate(state.turn, Offset.Zero)
        scale(1f / sqrt(state.squash) * grow, state.squash * grow, Offset.Zero)
        scale(scale, scale, Offset.Zero)
        translate(-box.left - box.side / 2, -box.top - box.side)
    }) {
        drawMascot(figure, state, MascotBrush(accent, spark, null))
    }
}

private class MascotBrush(val accent: Color, val spark: Color, val mono: Color?) {
    fun color(color: MascotColor) = mono ?: when (color) {
        MascotColor.Ink -> MascotInkColor
        MascotColor.Paper -> MascotPaperColor
        MascotColor.Accent -> accent
        MascotColor.Spark -> spark
        MascotColor.Cover -> MascotCoverColor
        MascotColor.Spine -> MascotSpineColor
        MascotColor.Tan -> MascotTanColor
    }

    fun blend(color: MascotColor) =
        if (mono != null && color == MascotColor.Paper) BlendMode.Clear else BlendMode.SrcOver
}

private fun DrawScope.drawMascot(figure: MascotFigure, state: MascotState, brush: MascotBrush) {
    val hasEyes = MascotPart.EyeLeft in figure.parts
    val parts = figure.parts.filterNot {
        (state.rightHandAway && it == MascotPart.HandRight) ||
            (hasEyes && !state.happy && it == MascotPart.EyesHappy) ||
            (hasEyes && state.happy && it in EyeParts)
    }
    parts.filter { it in Behind }.forEach { drawPart(it, figure, state, brush) }
    // The white edge goes under every part, so overlapping parts share one outline.
    if (brush.mono == null) {
        val edge = Stroke(width = MASCOT_OUTLINE_WIDTH, join = StrokeJoin.Round)
        parts.forEach { part ->
            placed(part, figure, state) {
                part.shapes.filter { it.edge }.forEach {
                    drawPath(paths.getValue(it), MascotPaperColor, style = edge)
                }
            }
        }
    }
    parts.filterNot { it in Behind }.forEach { part ->
        drawPart(part, figure, state, brush)
        if (part == MascotPart.PupilRight) drawLids(figure, state, brush)
    }
    // Eyes that turn happy mid script: the arcs take the place of the eyes.
    if (hasEyes && state.happy && MascotPart.EyesHappy !in parts) {
        drawPart(MascotPart.EyesHappy, figure, state, brush)
    }
}

private fun DrawScope.drawLids(figure: MascotFigure, state: MascotState, brush: MascotBrush) {
    if (state.lids <= 0f) return
    val lashes = MascotPart.Eyelids.shapes
    Eyes.forEachIndexed { index, eye ->
        val open = if (index == 0) state.openLeft else state.openRight
        val closed = (state.lids * (1f - open)).coerceIn(0f, 1f)
        if (closed <= 0f) return@forEachIndexed
        placed(eye, figure, state) {
            val outline = paths.getValue(eye.shapes.first())
            val bounds = outline.getBounds()
            val top = if (index == 0) LID_LEFT_TOP else LID_RIGHT_TOP
            clipPath(outline) {
                drawRect(
                    brush.color(MascotColor.Ink),
                    topLeft = Offset(bounds.left - 2f, top),
                    size = Size(bounds.width + 4f, LID_DROP * closed),
                )
            }
            // The clip leaves a hairline of the white eye around its rim.
            if (closed > RIM_FROM) drawPath(outline, brush.color(MascotColor.Ink), style = Stroke(width = LID_RIM))
        }
        if (closed > LASH_FROM && !state.happy) {
            placed(MascotPart.Eyelids, figure, state) { drawShape(lashes[index], brush) }
        }
    }
}

private fun DrawScope.drawPart(part: MascotPart, figure: MascotFigure, state: MascotState, brush: MascotBrush) {
    val alpha = figure.alphas[part] ?: 1f
    placed(part, figure, state) {
        part.shapes.forEach { drawShape(it, brush, alpha) }
    }
}

private fun DrawScope.drawShape(shape: MascotShape, brush: MascotBrush, alpha: Float = 1f) {
    val style = if (shape.stroke > 0f) {
        Stroke(width = shape.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    } else {
        Fill
    }
    drawPath(
        paths.getValue(shape),
        brush.color(shape.color),
        alpha = alpha,
        style = style,
        blendMode = brush.blend(shape.color),
    )
}

/** Draws with everything that moves [part]: the pose's turn, the head, the gaze and the eye size. */
private fun DrawScope.placed(part: MascotPart, figure: MascotFigure, state: MascotState, draw: DrawScope.() -> Unit) {
    val move = figure.moves[part]
    val pose = figure.pose
    withTransform({
        if (move != null) {
            move()
            return@withTransform
        }
        // The gaze is outside the pose's turn, so left stays screen left even upside down.
        if (part in Pupils && pose != null) translate(state.lookX * state.reachX, state.lookY * state.reachY)
        if (pose != null && part in pose.turned) rotate(pose.turn, Offset(pose.turnX, pose.turnY))
        if (part in Head) {
            translate(0f, state.headY)
            rotate(state.headTurn, Offset(MascotPart.Head.pivotX, MascotPart.Head.pivotY))
        }
        if (part in Pupils && pose == null) translate(state.lookX * state.reachX, state.lookY * state.reachY)
        if (part in EyeParts && part != MascotPart.EyesHappy) {
            val pivot = Offset(MascotPart.Eyelids.pivotX, MascotPart.Eyelids.pivotY)
            scale(state.eyeSize, state.eyeSize, pivot)
        }
    }) { draw() }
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
