package com.sanelink.app.ui.components

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.sanelink.app.ui.theme.rememberExitingValue
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.R
import com.sanelink.app.core.model.SanitizationStats
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.googleSansFlex
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rollTransition
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.collapseOut
import kotlinx.coroutines.launch

/** What the dashboard hero shows: the real state of automatic cleaning, not just the toggle. */
enum class ProtectionStatus {
    /** Every copied link is cleaned. */
    FULL,

    /** On, but only copies made with Copy buttons are seen. */
    PARTIAL,

    /** On, but the accessibility service that does the work isn't enabled. */
    NEEDS_SETUP,

    /** Turned off from the dashboard. */
    PAUSED
}

/** Heavy, wide, round: the app's display voice (same axes as the screen titles). */
private val HeroFont = googleSansFlex(weight = 900, width = 120f, roundness = 100f, opticalSize = 36f)

/** One shape per status, from the M3 Expressive shape library. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun shapeFor(status: ProtectionStatus): RoundedPolygon = when (status) {
    ProtectionStatus.FULL -> MaterialShapes.Cookie12Sided   // calm, scalloped
    ProtectionStatus.PARTIAL -> MaterialShapes.Cookie9Sided
    ProtectionStatus.NEEDS_SETUP -> MaterialShapes.Sunny     // asks for attention
    ProtectionStatus.PAUSED -> MaterialShapes.Boom           // chaos: insane links
}

/** How far the shape turns on each change, so the morph reads as one physical motion. */
private const val ShapeTurnDegrees = 60f

/**
 * Dashboard hero: the one bold block on the screen (M3 Expressive "hero moment").
 *
 * A shape from the expressive shape library holds the status face and morphs (with a turn)
 * whenever the status changes; the headline is set in the app's display face. Tapping the
 * card or the switch turns automatic cleaning on or off; when it can't work yet, a button
 * leads to setup.
 */
@Composable
fun ProtectionHero(
    status: ProtectionStatus,
    onToggle: (Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val isOn = status != ProtectionStatus.PAUSED
    val largeText = LocalDensity.current.fontScale > 1.3f

    // Filled primary while it works; inverse surface when it needs a step (it isn't an error,
    // and tertiary is the trackers tile's color right below); quiet when paused
    val containerColor by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.primary
            ProtectionStatus.NEEDS_SETUP -> scheme.inverseSurface
            ProtectionStatus.PAUSED -> scheme.surfaceContainerHigh
        },
        motion.defaultColorEffects,
        label = "heroContainer"
    )
    val contentColor by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.onPrimary
            ProtectionStatus.NEEDS_SETUP -> scheme.inverseOnSurface
            ProtectionStatus.PAUSED -> scheme.onSurface
        },
        motion.defaultColorEffects,
        label = "heroContent"
    )
    val shapeColor by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.primaryContainer
            ProtectionStatus.NEEDS_SETUP -> scheme.inversePrimary
            ProtectionStatus.PAUSED -> scheme.secondaryContainer
        },
        motion.defaultColorEffects,
        label = "heroShape"
    )
    val faceColor by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.onPrimaryContainer
            ProtectionStatus.NEEDS_SETUP -> scheme.inverseSurface
            ProtectionStatus.PAUSED -> scheme.onSecondaryContainer
        },
        motion.defaultColorEffects,
        label = "heroFace"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.98f else 1f, motion.fastSpatial, label = "heroPress")
    val corner by animateDpAsState(if (isPressed) 24.dp else 36.dp, motion.fastSpatialSpec(), label = "heroCorner")

    Surface(
        onClick = { onToggle(!isOn) },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner),
        color = containerColor,
        contentColor = contentColor,
        border = if (status == ProtectionStatus.PAUSED) {
            BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f))
        } else null,
        modifier = modifier
            .fillMaxWidth()
            // Setup grows out of the hero (container transform)
            .pageOrigin(PageOriginKeys.HOME_AUTO_SANITIZE, cornerRadius = 36.dp, color = containerColor)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Column(modifier = Modifier.padding(start = 22.dp, end = 18.dp, top = 22.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                StatusShape(
                    status = status,
                    shapeColor = shapeColor,
                    faceColor = faceColor,
                    reducedMotion = reducedMotion
                )
                Spacer(Modifier.weight(1f))
                ExpressiveSwitch(
                    checked = isOn,
                    onCheckedChange = onToggle,
                    filledContainer = if (status != ProtectionStatus.PAUSED) containerColor to contentColor else null
                )
            }

            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = status,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "heroCopy"
            ) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when (s) {
                            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> "Sane links on"
                            ProtectionStatus.NEEDS_SETUP -> "Almost sane"
                            ProtectionStatus.PAUSED -> "Insane links on"
                        },
                        style = TextStyle(
                            fontFamily = HeroFont,
                            fontWeight = FontWeight(900),
                            lineHeight = 36.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        // Large text: a second line instead of cutting the status off
                        maxLines = if (largeText) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 34.sp),
                        color = contentColor
                    )
                    Text(
                        text = when (s) {
                            ProtectionStatus.FULL -> "Every link you copy gets cleaned."
                            ProtectionStatus.PARTIAL -> "Links from Copy buttons get cleaned. Selected text needs one more step."
                            ProtectionStatus.NEEDS_SETUP -> "Turn on the accessibility service so links you copy get cleaned."
                            ProtectionStatus.PAUSED -> "Good luck with your insane links ig"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.82f)
                    )
                }
            }

            val setupVisible = status == ProtectionStatus.NEEDS_SETUP || status == ProtectionStatus.PARTIAL
            // Keeps its label while collapsing
            val setupStatus = rememberExitingValue(status.takeIf { setupVisible })
            AnimatedVisibility(
                visible = setupVisible,
                enter = motion.expandIn(reducedMotion),
                exit = motion.collapseOut(reducedMotion)
            ) {
                Button(
                    onClick = onOpenSetup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = contentColor,
                        contentColor = containerColor
                    ),
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Text(
                        text = if (setupStatus == ProtectionStatus.PARTIAL) "Catch every copy" else "Set up",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * The status shape: morphs from the previous status' shape to the new one, turning as it
 * goes, with the status face on top. Idle otherwise (no running animation on the dashboard).
 */
@Composable
private fun StatusShape(
    status: ProtectionStatus,
    shapeColor: Color,
    faceColor: Color,
    reducedMotion: Boolean
) {
    val motion = LocalMotionScheme.current
    var from by remember { mutableStateOf(shapeFor(status)) }
    var to by remember { mutableStateOf(shapeFor(status)) }
    val morph = remember(from, to) { Morph(from, to) }
    val progress = remember { Animatable(1f) }
    val turn = remember { Animatable(0f) }
    var turnTarget by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(status) {
        val target = shapeFor(status)
        if (target == to) return@LaunchedEffect
        from = to
        to = target
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        turnTarget += ShapeTurnDegrees
        launch { turn.animateTo(turnTarget, motion.defaultSpatial) }
        progress.animateTo(1f, motion.slowSpatial)
    }

    val path = remember { Path() }
    Box(modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = turn.value }
        ) {
            drawMorph(morph, progress.value.coerceIn(0f, 1f), path, shapeColor)
        }
        AnimatedContent(
            targetState = status == ProtectionStatus.PAUSED,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "heroFace"
        ) { paused ->
            Icon(
                painter = painterResource(
                    if (paused) R.drawable.ic_sentiment_extremely_dissatisfied else R.drawable.ic_sentiment_calm
                ),
                contentDescription = null,
                tint = faceColor,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

/** Draws [morph] at [progress], scaled from the shape library's unit square to this canvas. */
private fun DrawScope.drawMorph(morph: Morph, progress: Float, path: Path, color: Color) {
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

// ---------------------------------------------------------------------------------------------
// Impact numbers
// ---------------------------------------------------------------------------------------------

private val NumberFont = googleSansFlex(weight = 900, width = 118f, roundness = 60f, opticalSize = 48f)

/**
 * The totals as editorial numbers: trackers removed leads in large display type, links
 * cleaned supports it. Values roll in the direction they changed.
 */
@Composable
fun ImpactNumbers(stats: SanitizationStats, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "${stats.trackersRemoved} trackers removed from ${stats.linksCleaned} links"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ImpactNumber(
                value = stats.trackersRemoved,
                label = if (stats.trackersRemoved == 1L) "tracker removed" else "trackers removed",
                size = 52,
                color = scheme.primary,
                modifier = Modifier.weight(1.3f)
            )
            ImpactNumber(
                value = stats.linksCleaned,
                label = if (stats.linksCleaned == 1L) "link cleaned" else "links cleaned",
                size = 30,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ImpactNumber(value: Long, label: String, size: Int, color: Color, modifier: Modifier = Modifier) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    Column(modifier = modifier) {
        AnimatedContent(
            targetState = value,
            transitionSpec = { motion.rollTransition(up = targetState > initialState, reducedMotion = reducedMotion) },
            label = "impactNumber"
        ) { v ->
            Text(
                text = "%,d".format(v),
                style = TextStyle(
                    fontFamily = NumberFont,
                    fontWeight = FontWeight(900),
                    letterSpacing = (-1).sp,
                    lineHeight = (size + 4).sp
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = (size * 0.5f).sp, maxFontSize = size.sp),
                color = color
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // Narrow screens: wrap rather than run into the neighbouring number
            maxLines = 2
        )
    }
}
