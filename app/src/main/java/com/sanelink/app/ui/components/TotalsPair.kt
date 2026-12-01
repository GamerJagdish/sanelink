package com.sanelink.app.ui.components

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import android.icu.text.CompactDecimalFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.R
import com.sanelink.app.core.model.SanitizationStats
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.googleSansFlex
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rollTransition
import kotlinx.coroutines.launch
import java.util.Locale

/** Gap between the two tiles: tighter than the gap to the hero, so the pair reads as one unit. */
private val Seam = 6.dp

/** Tile padding at the sides; numbers are measured against the width inside it. */
private val TilePadding = 18.dp

/** Below this inner width, the tiles stack. */
private val MinInnerWidth = 84.dp

private val NumberStyle = TextStyle(
    fontFamily = DisplayNumberFont,
    fontWeight = FontWeight(900),
    letterSpacing = (-1.5).sp
)

private val LabelStyle = TextStyle(
    fontFamily = googleSansFlex(weight = 650, width = 100f, roundness = 60f, opticalSize = 14f),
    fontSize = 15.sp,
    lineHeight = 18.sp
)

/** Number sizes tried, largest first: both numbers use the largest one where both fit. */
private val NumberSizes = (56 downTo 28 step 4).toList()

/** "1,234", or "12K" from 10,000 on, so a big total doesn't shrink both numbers to the floor. */
private fun formatTotal(value: Long): String =
    if (value < 10_000) "%,d".format(value)
    else CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT).format(value)

/**
 * The totals as a joined pair of equal tiles, the same split-pill language as a button group:
 * trackers on tertiary (the app's tracker color) and links on secondary. A library shape bleeds
 * off each tile's outer corner and ratchets round a notch whenever its number grows. Both
 * numbers always share one measured size; on very narrow screens or huge font scales the
 * tiles stack.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TotalsPair(stats: SanitizationStats, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val trackersText = formatTotal(stats.trackersRemoved)
    val linksText = formatTotal(stats.linksCleaned)
    val texts = listOf(trackersText, linksText)
    val trackersLabel = if (stats.trackersRemoved == 1L) "tracker removed" else "trackers removed"
    val linksLabel = if (stats.linksCleaned == 1L) "link cleaned" else "links cleaned"
    val labels = listOf(trackersLabel, linksLabel)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fullWidth = maxWidth
        val sideWidth = (fullWidth - Seam) / 2
        val sideSize = rememberSharedNumberSize(texts, sideWidth - TilePadding * 2)
        val stackedSize = rememberSharedNumberSize(texts, fullWidth - TilePadding * 2)
        val sideLabelLines = rememberLabelLines(labels, sideWidth - TilePadding * 2)
        val stackedLabelLines = rememberLabelLines(labels, fullWidth - TilePadding * 2)
        // Side by side only while the numbers fit and no label word has to break
        val stacked = sideWidth - TilePadding * 2 < MinInnerWidth || sideSize == null || sideLabelLines == null

        val trackers: @Composable (Modifier, Shape, Boolean, TextUnit, Dp, Int) -> Unit = { m, shape, atStart, size, width, lines ->
            TotalTile(
                value = stats.trackersRemoved,
                label = trackersLabel,
                description = "${"%,d".format(stats.trackersRemoved)} trackers removed",
                polygon = MaterialShapes.SoftBurst,
                notch = 36f, // 10 points: a notch lands on the same pose
                icon = R.drawable.ic_shield,
                container = scheme.tertiary,
                onContainer = scheme.onTertiary,
                stamp = scheme.tertiaryContainer,
                onStamp = scheme.onTertiaryContainer,
                shape = shape,
                stampAtStart = atStart,
                numberSize = size,
                tileWidth = width,
                labelLines = lines,
                modifier = m
            )
        }
        val links: @Composable (Modifier, Shape, TextUnit, Dp, Int) -> Unit = { m, shape, size, width, lines ->
            TotalTile(
                value = stats.linksCleaned,
                label = linksLabel,
                description = "${"%,d".format(stats.linksCleaned)} links cleaned",
                polygon = MaterialShapes.Clover4Leaf,
                notch = 90f, // 4 leaves
                icon = R.drawable.ic_cleaning_services,
                container = scheme.secondary,
                onContainer = scheme.onSecondary,
                stamp = scheme.secondaryContainer,
                onStamp = scheme.onSecondaryContainer,
                shape = shape,
                stampAtStart = false,
                numberSize = size,
                tileWidth = width,
                labelLines = lines,
                modifier = m
            )
        }

        if (!stacked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Seam)
            ) {
                val size = sideSize ?: NumberSizes.last().sp
                val lines = sideLabelLines ?: 2
                trackers(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    RoundedCornerShape(topStart = 32.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 32.dp),
                    true, size, sideWidth, lines
                )
                links(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    RoundedCornerShape(topStart = 10.dp, topEnd = 32.dp, bottomEnd = 32.dp, bottomStart = 10.dp),
                    size, sideWidth, lines
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Seam)) {
                val size = stackedSize ?: NumberSizes.last().sp
                val lines = stackedLabelLines ?: 2
                trackers(
                    Modifier.fillMaxWidth(),
                    RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomEnd = 10.dp, bottomStart = 10.dp),
                    false, size, fullWidth, lines
                )
                links(
                    Modifier.fillMaxWidth(),
                    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomEnd = 32.dp, bottomStart = 32.dp),
                    size, fullWidth, lines
                )
            }
        }
    }
}

/**
 * How many lines the longer of [labels] takes at [maxWidth] (both tiles then reserve that many,
 * so the numbers line up), or null if a word would have to break mid-word or it needs more than
 * two lines.
 */
@Composable
private fun rememberLabelLines(labels: List<String>, maxWidth: Dp): Int? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, maxWidth, density) {
        val maxPx = with(density) { maxWidth.toPx() }
        if (maxPx <= 0f) return@remember null
        val wordsFit = labels.flatMap { it.split(' ') }.all { word ->
            measurer.measure(word, LabelStyle, maxLines = 1, softWrap = false).size.width <= maxPx
        }
        if (!wordsFit) return@remember null
        val lines = labels.maxOf { label ->
            measurer.measure(label, LabelStyle, constraints = Constraints(maxWidth = maxPx.toInt())).lineCount
        }
        lines.takeIf { it <= 2 }
    }
}

/** The largest of [NumberSizes] at which every text fits [maxWidth] on one line, or null. */
@Composable
private fun rememberSharedNumberSize(texts: List<String>, maxWidth: Dp): TextUnit? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, maxWidth, density) {
        val maxPx = with(density) { maxWidth.toPx() }
        if (maxPx <= 0f) return@remember null
        NumberSizes.firstOrNull { s ->
            texts.all { text ->
                measurer.measure(text, NumberStyle.copy(fontSize = s.sp), maxLines = 1, softWrap = false).size.width <= maxPx
            }
        }?.sp
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalTile(
    value: Long,
    label: String,
    description: String,
    polygon: RoundedPolygon,
    notch: Float,
    @DrawableRes icon: Int,
    container: Color,
    onContainer: Color,
    stamp: Color,
    onStamp: Color,
    shape: Shape,
    stampAtStart: Boolean,
    numberSize: TextUnit,
    tileWidth: Dp,
    labelLines: Int,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val stampSize = (tileWidth * 0.66f).coerceIn(84.dp, 100.dp)
    // Shape tension: about 78% of the stamp shows, the tile's clip cuts the rest
    val bleed = stampSize * 0.22f

    // Ratchets round a notch when the number grows; never on first show or when coming back
    val turn = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    var turnTarget by remember { mutableFloatStateOf(0f) }
    var last by rememberSaveable { mutableLongStateOf(value) }
    LaunchedEffect(value) {
        val grew = value > last
        last = value
        if (!grew || reducedMotion) return@LaunchedEffect
        turnTarget += notch
        launch { turn.animateTo(turnTarget, motion.defaultSpatial) }
        pop.animateTo(1.08f, motion.fastSpatial)
        pop.animateTo(1f, motion.fastSpatial)
    }
    val clipShape = polygon.toShape()

    Box(
        modifier = modifier
            .clip(shape)
            .background(container)
            .heightIn(min = 160.dp)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Box(
            Modifier
                .align(if (stampAtStart) Alignment.TopStart else Alignment.TopEnd)
                .offset(x = if (stampAtStart) -bleed else bleed, y = -bleed)
                .size(stampSize)
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        rotationZ = turn.value
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .clip(clipShape)
                    .background(stamp)
            )
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = onStamp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(start = TilePadding, end = TilePadding, bottom = TilePadding)
        ) {
            // Text starts below the stamp's visible edge and sits at the bottom
            Spacer(Modifier.height(stampSize * 0.78f + 6.dp))
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = value,
                transitionSpec = { motion.rollTransition(up = targetState > initialState, reducedMotion = reducedMotion) },
                label = "total"
            ) { v ->
                Text(
                    text = formatTotal(v),
                    style = NumberStyle.copy(fontSize = numberSize, lineHeight = numberSize),
                    maxLines = 1,
                    softWrap = false,
                    color = onContainer
                )
            }
            Spacer(Modifier.height(2.dp))
            // Both tiles reserve the same lines, so their numbers sit level, and on two lines both
            // labels break the same way ("links / cleaned" under "trackers / removed")
            Text(
                text = if (labelLines >= 2) label.replaceFirst(' ', '\n') else label,
                style = LabelStyle,
                minLines = labelLines,
                maxLines = labelLines,
                overflow = TextOverflow.Ellipsis,
                color = onContainer
            )
        }
    }
}
