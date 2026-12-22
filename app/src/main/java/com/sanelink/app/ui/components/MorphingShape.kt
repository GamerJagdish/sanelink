package com.sanelink.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

/**
 * A shape from the M3 Expressive shape library that morphs into the next one whenever [shape]
 * changes, turning by [turnDegrees] as it goes so the change reads as one physical motion.
 * Idle otherwise: nothing runs while the shape stays the same. [content] sits on top, centered,
 * and doesn't turn.
 */
@Composable
fun MorphingShape(
    shape: RoundedPolygon,
    color: Color,
    modifier: Modifier = Modifier,
    turnDegrees: Float = 60f,
    content: @Composable BoxScope.() -> Unit = {}
) = MorphingShape(shape = shape, color = { color }, modifier = modifier, turnDegrees = turnDegrees, content = content)

/**
 * [MorphingShape] with its fill read while drawing, so an animated [color] repaints the shape
 * without recomposing it (or its [content]) every frame. [spin] adds degrees of the caller's own
 * to the turn and is read while drawing too.
 */
@Composable
fun MorphingShape(
    shape: RoundedPolygon,
    color: () -> Color,
    modifier: Modifier = Modifier,
    turnDegrees: Float = 60f,
    spin: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit = {}
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    var from by remember { mutableStateOf(shape) }
    var to by remember { mutableStateOf(shape) }
    val morph = remember(from, to) { Morph(from, to) }
    val progress = remember { Animatable(1f) }
    val turn = remember { Animatable(0f) }
    var turnTarget by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shape) {
        if (shape == to) return@LaunchedEffect
        // Interrupted before getting halfway: keep morphing out of the shape it was leaving,
        // which is nearer to what's drawn than the half-reached target
        if (progress.value >= 0.5f) from = to
        to = shape
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        turnTarget += turnDegrees
        launch { turn.animateTo(turnTarget, motion.defaultSpatial) }
        progress.animateTo(1f, motion.slowSpatial)
    }

    val path = remember { Path() }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = turn.value + spin() }
        ) {
            drawMorph(morph, progress.value.coerceIn(0f, 1f), path, color())
        }
        content()
    }
}

/** Draws [morph] at [progress], scaled from the shape library's unit square to this canvas. */
internal fun DrawScope.drawMorph(morph: Morph, progress: Float, path: Path, color: Color) {
    path.reset()
    morph.asCubics(progress).forEachIndexed { i, c ->
        if (i == 0) path.moveTo(c.anchor0X * size.width, c.anchor0Y * size.height)
        path.cubicTo(
            c.control0X * size.width, c.control0Y * size.height,
            c.control1X * size.width, c.control1Y * size.height,
            c.anchor1X * size.width, c.anchor1Y * size.height
        )
    }
    path.close()
    drawPath(path, color)
}
