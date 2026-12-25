package com.sanelink.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.R
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import kotlinx.coroutines.launch

/*
 * Building blocks of the Auto-Sanitize page: its masthead (the dashboard hero's anatomy, with
 * two coverage lanes in place of a paragraph) and its setup steps (segmented rule rows whose
 * badge says where each step stands).
 */

/** Where one setup step stands. Only one step on the page is ever [NEXT]. */
internal enum class AutoStepState {
    /** Waits on an earlier step: the row sinks like an off rule and offers nothing. */
    LATER,

    /** Can be done, but isn't what the page asks for first. */
    TODO,

    /** The page's one next step: the hero's Sunny and the only filled button. */
    NEXT,

    /** Done: the badge turns into the hero's calm cookie with a check. */
    DONE
}

// ---- Masthead ---------------------------------------------------------------------------------

/** What the dashboard hero and the masthead are colored with for each status. */
@Immutable
internal class AutoMastheadColors(val container: Color, val content: Color, val shape: Color, val face: Color)

/**
 * The colors for [status], eased with the color effects spring. Filled primary while it works;
 * inverse surface when it needs a step (it isn't an error, and tertiary is the color of the
 * dashboard's trackers tile, right below the hero); quiet when paused.
 */
@Composable
internal fun rememberAutoMastheadColors(status: ProtectionStatus): AutoMastheadColors {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.primary
            ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> scheme.inverseSurface
            ProtectionStatus.PAUSED -> scheme.surfaceContainerHigh
        },
        motion.defaultColorEffects,
        label = "mastheadContainer"
    )
    val content by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.onPrimary
            ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> scheme.inverseOnSurface
            ProtectionStatus.PAUSED -> scheme.onSurface
        },
        motion.defaultColorEffects,
        label = "mastheadContent"
    )
    val shape by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.primaryContainer
            ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> scheme.inversePrimary
            ProtectionStatus.PAUSED -> scheme.secondaryContainer
        },
        motion.defaultColorEffects,
        label = "mastheadShape"
    )
    val face by animateColorAsState(
        when (status) {
            ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> scheme.onPrimaryContainer
            ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> scheme.inverseSurface
            ProtectionStatus.PAUSED -> scheme.onSecondaryContainer
        },
        motion.defaultColorEffects,
        label = "mastheadFace"
    )
    return AutoMastheadColors(container, content, shape, face)
}

/** One shape per status, from the M3 Expressive shape library. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun autoStatusPolygon(status: ProtectionStatus): RoundedPolygon = when (status) {
    ProtectionStatus.FULL -> MaterialShapes.Cookie12Sided   // calm, scalloped
    ProtectionStatus.PARTIAL -> MaterialShapes.Cookie9Sided
    ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> MaterialShapes.Sunny     // asks for attention
    ProtectionStatus.PAUSED -> MaterialShapes.Boom           // chaos: insane links
}

/** The hero's status shape and face at any size; morphs (with a turn) when the status changes. */
@Composable
internal fun AutoStatusShape(
    status: ProtectionStatus,
    shapeColor: Color,
    faceColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    MorphingShape(
        shape = autoStatusPolygon(status),
        color = shapeColor,
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { },
        turnDegrees = 60f
    ) {
        AnimatedContent(
            targetState = status == ProtectionStatus.PAUSED,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "mastheadFace"
        ) { paused ->
            Icon(
                painter = painterResource(
                    if (paused) R.drawable.ic_sentiment_extremely_dissatisfied else R.drawable.ic_sentiment_calm
                ),
                contentDescription = null,
                tint = faceColor,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

/** One coverage lane: what kind of copy it is, whether it's caught and how. */
@Immutable
internal class AutoLaneModel(val label: String, val caption: String, val caught: Boolean, val spoken: String)

/**
 * Two joined lanes, split like the dashboard totals: side by side, or stacked when narrow or
 * with large text. A lane that isn't caught yet is a button to the step that fixes it.
 */
@Composable
internal fun AutoCoverageLanes(
    first: AutoLaneModel,
    second: AutoLaneModel,
    colors: AutoMastheadColors,
    onLane: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = maxWidth < 248.dp || fontScale > 1.3f
        if (!stacked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(LaneSeam)
            ) {
                AutoLane(
                    first,
                    RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 24.dp),
                    colors,
                    { onLane(0) },
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                AutoLane(
                    second,
                    RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 8.dp),
                    colors,
                    { onLane(1) },
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(LaneSeam)) {
                AutoLane(
                    first,
                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 8.dp, bottomStart = 8.dp),
                    colors,
                    { onLane(0) },
                    Modifier.fillMaxWidth()
                )
                AutoLane(
                    second,
                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 24.dp, bottomStart = 24.dp),
                    colors,
                    { onLane(1) },
                    Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private val LaneSeam = 4.dp

@Composable
private fun AutoLane(
    model: AutoLaneModel,
    shape: Shape,
    colors: AutoMastheadColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val caught = model.caught
    val container = animateColorAsState(
        if (caught) colors.shape else colors.content.copy(alpha = 0.12f), motion.defaultColorEffects, label = "laneContainer"
    )
    val content by animateColorAsState(
        if (caught) colors.face else colors.content, motion.defaultColorEffects, label = "laneContent"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "lanePress")
    // Pops once when it turns caught (not on first showing, and not with reduced motion)
    val pop = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(caught) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (caught && !reducedMotion) {
            pop.animateTo(1.04f, motion.fastSpatial)
            pop.animateTo(1f, motion.fastSpatial)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .graphicsLayer {
                val s = press.value * pop.value
                scaleX = s
                scaleY = s
                this.shape = shape
                clip = true
            }
            .drawBehind { drawRect(container.value) }
            // A caught lane is plain text, not a disabled button
            .then(
                if (caught) Modifier else Modifier.clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = "Show how",
                    onClick = onClick
                )
            )
            .clearAndSetSemantics {
                contentDescription = model.spoken
                liveRegion = LiveRegionMode.Polite
                if (!caught) {
                    role = Role.Button
                    onClick("Show how") { onClick(); true }
                }
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        AnimatedContent(caught, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "laneIcon") { isCaught ->
            Icon(
                painter = painterResource(if (isCaught) R.drawable.ic_check else R.drawable.ic_remove),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            LaneLabel(model.label, content)
            Text(
                text = model.caption,
                style = MaterialTheme.typography.labelMedium,
                color = if (caught) content else content.copy(alpha = 0.8f)
            )
        }
        AnimatedVisibility(
            visible = !caught,
            enter = if (reducedMotion) fadeIn(motion.fastEffects)
            else fadeIn(motion.defaultEffectsSpec()) + expandHorizontally(motion.defaultSpatialSpec()),
            exit = if (reducedMotion) fadeOut(motion.fastEffects)
            else fadeOut(motion.fastEffectsSpec()) + shrinkHorizontally(motion.fastPageSpec())
        ) {
            Row {
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** The smallest size a lane label shrinks to before it goes one word per line. */
private val LaneLabelMinOneLine = 12.sp

/**
 * A lane's label on one line, shrinking a little if it must. When even that is too wide it
 * goes one word per line, never broken inside a word ("Selected" used to split as
 * "Selecte / d" at large text). A plain Layout, not BoxWithConstraints, because the lanes
 * are measured by their intrinsic height.
 */
@Composable
private fun LaneLabel(label: String, color: Color) {
    val style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    Layout(
        content = {
            Text(
                text = label,
                style = style,
                color = color,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = LaneLabelMinOneLine, maxFontSize = style.fontSize)
            )
            Text(
                text = label.split(' ').joinToString("\n"),
                style = style,
                color = color,
                softWrap = false,
                maxLines = 2,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize)
            )
        }
    ) { measurables, constraints ->
        val oneLineWidth = measurer.measure(
            text = label,
            style = style.copy(fontSize = LaneLabelMinOneLine),
            softWrap = false,
            maxLines = 1
        ).size.width
        val fits = !constraints.hasBoundedWidth || oneLineWidth <= constraints.maxWidth
        val placeable = measurables[if (fits) 0 else 1].measure(constraints.copy(minHeight = 0))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

// ---- Setup steps ------------------------------------------------------------------------------

/** A heading over a group of steps on the sheet, laid out like the Recent links day headings. */
@Composable
internal fun AutoSectionHead(title: String, subline: String, spoken: String, gutter: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = gutter + 8.dp, end = gutter + 4.dp, top = 28.dp, bottom = 12.dp)
            .clearAndSetSemantics {
                heading()
                contentDescription = spoken
            }
    ) {
        Text(
            text = title,
            style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
            color = scheme.onSurface,
            maxLines = if (fontScale > 1.3f) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 26.sp)
        )
        Text(text = subline, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

/** A step's button: a label and an icon. */
@Immutable
internal class AutoStepAction(val label: String, val icon: Int, val onClick: () -> Unit)

/**
 * One setup step on the sheet: a badge that says where it stands, the step's name and one
 * two-tone line, then optional [extra] content, its button and a [footer]. A step that waits
 * on an earlier one sinks like an off rule and offers no button.
 */
@Composable
internal fun AutoStepRow(
    index: Int,
    count: Int,
    state: AutoStepState,
    icon: Int,
    title: String,
    subline: AnnotatedString,
    sublinePlain: String,
    compact: Boolean,
    action: AutoStepAction?,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val off = animateFloatAsState(if (state == AutoStepState.LATER) 1f else 0f, motion.defaultEffects, label = "stepOff")
    ConfirmWhenDone(state == AutoStepState.DONE)
    val stateWord = when (state) {
        AutoStepState.DONE -> "done"
        AutoStepState.NEXT -> "next step"
        AutoStepState.LATER -> "not yet"
        AutoStepState.TODO -> null
    }
    val spoken = listOfNotNull(title, stateWord, sublinePlain.takeIf { it.isNotBlank() }).joinToString(", ")
    val badge = if (compact) 40.dp else 48.dp
    val gap = if (compact) 12.dp else 14.dp
    val indent = if (compact) 0.dp else badge + gap
    RuleRowShell(
        index = index,
        count = count,
        off = off,
        interaction = remember { MutableInteractionSource() },
        action = Modifier.padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
        modifier = modifier
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AutoStepBadge(state, icon, badge, compact)
                Spacer(Modifier.width(gap))
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = 1f - 0.4f * off.value }
                        .clearAndSetSemantics { contentDescription = spoken }
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                    Text(text = subline, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            if (extra != null) Box(Modifier.padding(start = indent)) { extra() }
            // Keeps its button while it folds away
            val visible = action != null && state != AutoStepState.LATER
            val shown = rememberExitingValue(action.takeIf { visible })
            AnimatedVisibility(
                visible = visible,
                enter = motion.expandIn(reducedMotion),
                exit = motion.collapseOut(reducedMotion)
            ) {
                if (shown != null) {
                    AutoStepActionPill(
                        action = shown,
                        filled = state == AutoStepState.NEXT,
                        modifier = Modifier.padding(start = indent, top = 12.dp)
                    )
                }
            }
            if (footer != null) Box(Modifier.padding(start = indent)) { footer() }
        }
    }
}

/**
 * Content under a step's line that comes and goes: it grows in and folds away, keeping what
 * it showed, and brings the gap above it along.
 */
@Composable
internal fun AutoStepExtra(visible: Boolean, content: @Composable () -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = motion.expandIn(reducedMotion),
        exit = motion.collapseOut(reducedMotion)
    ) {
        Box(Modifier.padding(top = 12.dp)) { content() }
    }
}

/** A step's badge: slanted while waiting, sunny when it's next, the calm cookie with a check once done. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AutoStepBadge(state: AutoStepState, icon: Int, size: Dp, compact: Boolean) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val shape = when (state) {
        AutoStepState.LATER, AutoStepState.TODO -> MaterialShapes.Slanted
        AutoStepState.NEXT -> MaterialShapes.Sunny
        AutoStepState.DONE -> MaterialShapes.Cookie12Sided
    }
    val fill by animateColorAsState(
        when (state) {
            AutoStepState.LATER, AutoStepState.TODO -> scheme.surfaceContainerHighest
            AutoStepState.NEXT -> scheme.inverseSurface
            AutoStepState.DONE -> scheme.primaryContainer
        },
        motion.defaultColorEffects,
        label = "stepBadgeFill"
    )
    val tint by animateColorAsState(
        when (state) {
            AutoStepState.LATER, AutoStepState.TODO -> scheme.onSurfaceVariant
            AutoStepState.NEXT -> scheme.inverseOnSurface
            AutoStepState.DONE -> scheme.onPrimaryContainer
        },
        motion.defaultColorEffects,
        label = "stepBadgeIcon"
    )
    MorphingShape(
        shape = shape,
        color = fill,
        modifier = Modifier
            .size(size)
            .clearAndSetSemantics { },
        turnDegrees = 60f
    ) {
        AnimatedContent(
            targetState = state == AutoStepState.DONE,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "stepBadgeGlyph"
        ) { done ->
            Icon(
                painter = painterResource(if (done) R.drawable.ic_check else icon),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp)
            )
        }
    }
}

/** A step's button: filled primary only for the page's one next step, tonal otherwise. */
@Composable
private fun AutoStepActionPill(action: AutoStepAction, filled: Boolean, modifier: Modifier = Modifier) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val container by animateColorAsState(
        if (filled) scheme.primary else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "stepActionContainer"
    )
    val content by animateColorAsState(
        if (filled) scheme.onPrimary else scheme.onSurface, motion.defaultColorEffects, label = "stepActionContent"
    )
    PressableSurface(
        onClick = {
            scope.launch { context.performClickHapticIfEnabled() }
            action.onClick()
        },
        color = container,
        contentColor = content,
        restingCorner = 24,
        modifier = modifier
            .heightIn(min = 48.dp)
    ) {
        AnimatedContent(
            targetState = action.label to action.icon,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "stepActionLabel"
        ) { (label, icon) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * A firm tick when a step becomes done while the page is open (back from Settings or Shizuku,
 * or a grant picked up by the poll); never on first showing, so opening or rotating is quiet.
 */
@Composable
private fun ConfirmWhenDone(done: Boolean) {
    val context = LocalContext.current
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(done) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (done) context.performConfirmHapticIfEnabled()
    }
}
