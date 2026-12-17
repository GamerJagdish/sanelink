package com.sanelink.app.ui.components.navbar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sanelink.app.ui.components.NavDestination
import com.sanelink.app.ui.components.NavIconMotion
import com.sanelink.app.ui.components.NavLabel
import com.sanelink.app.ui.components.dock.DockLeaving
import com.sanelink.app.ui.components.dock.LocalDockLeaving
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.delayed
import com.sanelink.app.ui.theme.rememberExitingValue
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.material3.Material3
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Space around the toolbar: from the screen edges and above the gesture area. */
private val EdgeMargin = 12.dp

/** Gap between the docked card and the toolbar. */
private val DockGap = 4.dp

/** Corner of the outer ends of the stack: the toolbar alone is fully rounded (64dp tall). */
private val OuterCorner = 32.dp

/** Corner where the docked card meets the toolbar: small, so the two read as one stack. */
private val InnerCorner = 10.dp

/** Inset of the items in the toolbar; the indicator's ends sit concentric in the 32dp pill. */
private val ToolbarPadding = 8.dp

/** Widest the docked stack gets, so a tablet or landscape window doesn't get a 900dp bar of three icons. */
private val MaxDockedWidth = 640.dp

private val IconSize = 24.dp
private val ItemHeight = 48.dp

/** Horizontal padding inside each item, and the gap between the selected icon and its label. */
private val ItemPadding = 16.dp
private val LabelGap = 8.dp

/** Docked, the indicator takes up to this much of an item's share of the spare width. */
private val IndicatorMaxGrowth = 24.dp

/** The indicator mid-transit: this much wider and this much flatter than at rest. */
private const val IndicatorMaxStretch = 0.4f
private const val IndicatorMaxSquash = 0.1f

/** How close (in items) the indicator must be for an item to show its label. */
private const val LabelArrival = 0.35f

private const val PressedScale = 0.85f

/** Downward kick for a tap too quick to show the squish, so it still dips and bounces. */
private const val TapImpulse = -4f

/** Icon signatures: how far the broom swings out, the shield's pop (scale/s), the gear's step. */
private const val SweepAngle = -28f
private const val PopVelocity = 7f
private const val SpinStep = 120f

/** The toolbar's recoil as it pushes a card out, and its dip as it swallows one (scale units/s). */
private const val PushKick = 3f
private const val SwallowKick = 1.5f

/**
 * Leaving, the card slides straight back in (with its content going at the same moment) and the
 * toolbar starts pulling in just after, so the card is gone before the toolbar's top corners
 * round off; the toolbar dips as it takes the card in.
 */
private const val NarrowDelayMillis = 80
private const val SwallowDelayMillis = 60

/** On its way in or out, the card fades through the last part of its travel, so no edge of it lingers. */
private const val CardFadeZone = 0.35f

/** Swipe-down dismissal: how far (of the card's height) or how fast (dp/s) a pull must go. */
private const val SwipeAwayFraction = 0.4f
private val SwipeAwayVelocity = 700.dp

/** Pulling the card up only stretches it this much of the finger's travel. */
private const val PullUpResistance = 0.15f

/**
 * SaneLink's navigation bar: an M3 Expressive floating toolbar of frosted glass.
 *
 * Alone it is a compact pill centered above the gesture area. One filled pill marks the current
 * screen: it rides the pager itself (finger included), stretching and flattening like a drop
 * of liquid between items and coming to rest the moment the page does. The item it reaches shows
 * its label beside the icon, and a newly selected icon acts out what it is (the broom sweeps,
 * the shield pops, the gear turns), settling without a wobble. Only the toolbar itself bounces.
 *
 * [dock] (messages, a link in the clipboard) docks on top: the toolbar widens to the full width,
 * spreading its items, and recoils as it pushes the card up; the card slides up out of it and
 * settles, its content arriving in a stagger. Leaving runs the other way: content first, then the
 * card slides back down into the toolbar as the two pull in together. The card keeps its full
 * height in layout while it is shown (only its drawing grows), so the screens never relayout
 * frame by frame.
 */
@Composable
internal fun FloatingNavBar(
    items: List<NavDestination>,
    selectedIndex: Int,
    pagePosition: () -> Float,
    onSelect: (Int) -> Unit,
    dock: (@Composable () -> Unit)?,
    hazeState: HazeState?,
    reducedMotion: Boolean,
    onBarHeight: (Int) -> Unit,
    onDockSwipedAway: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val docked = dock != null
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Below the toolbar: the gap above the gesture area, and the gesture area itself
    val belowToolbar = WindowInsets.navigationBars.getBottom(density) + with(density) { EdgeMargin.roundToPx() }
    val heldDock = rememberExitingValue(dock)

    // 0 = compact toolbar, 1 = full width under a card
    val widen = remember { Animatable(if (docked) 1f else 0f) }
    // The card's growth: 0 = squashed into the toolbar, 1 = the full card (overshoots)
    val grow = remember { Animatable(if (docked) 1f else 0f) }
    // The toolbar's recoil and dip (0 at rest)
    val give = remember { Animatable(0f) }
    var cardPresent by remember { mutableStateOf(docked) }
    // Tells the card's content to play its exit
    val leaving = remember { DockLeaving() }
    // How far the card has been pulled down by a swipe (px)
    val pull = remember { Animatable(0f) }

    LaunchedEffect(docked, reducedMotion) {
        if (docked) {
            cardPresent = true
            leaving.value = false
            if (reducedMotion) {
                widen.snapTo(1f)
                grow.animateTo(1f, motion.fastEffects)
                return@LaunchedEffect
            }
            // Coming back mid-exit: carry on from where it is, without the opening beats
            val fresh = grow.value < 0.01f
            if (fresh) pull.snapTo(0f) else launch { pull.animateTo(0f, motion.fastSpatial) }
            coroutineScope {
                // The toolbar widens and the card grows out of it together, sharing one width
                launch { widen.animateTo(1f, motion.defaultSpatial) }
                if (fresh) launch { give.animateTo(0f, motion.fastSpatial, initialVelocity = PushKick) }
                // Its height on the bouncier spring: it stretches up past its size and settles
                launch { grow.animateTo(1f, motion.fastSpatial) }
            }
        } else {
            if (!cardPresent) return@LaunchedEffect
            leaving.value = true
            if (reducedMotion) {
                grow.animateTo(0f, motion.fastEffects)
                widen.snapTo(0f)
            } else {
                val wasOut = grow.value > 0.5f
                coroutineScope {
                    // The card slides back in at once, content going with it; the toolbar pulls in
                    // right behind it, the two sharing one width throughout
                    launch { grow.animateTo(0f, motion.fastPage) }
                    launch { widen.animateTo(0f, motion.defaultPage.delayed(NarrowDelayMillis)) }
                    if (wasOut) {
                        launch { give.animateTo(0f, motion.fastPage.delayed(SwallowDelayMillis), initialVelocity = SwallowKick) }
                    }
                }
            }
            cardPresent = false
        }
    }

    // The toolbar's width alone (its items and padding), so the card above can match it
    val toolbarNatural = remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = EdgeMargin, end = EdgeMargin, bottom = EdgeMargin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (cardPresent && heldDock != null) {
            DockCard(
                hazeState = hazeState,
                pull = pull,
                onSwipedAway = onDockSwipedAway,
                natural = { toolbarNatural.intValue },
                widen = { widen.value },
                grow = { grow.value },
                reducedMotion = reducedMotion
            ) {
                CompositionLocalProvider(LocalDockLeaving provides leaving, content = heldDock)
            }
        }
        Toolbar(
            items = items,
            selectedIndex = selectedIndex,
            pagePosition = pagePosition,
            onSelect = onSelect,
            hazeState = hazeState,
            reducedMotion = reducedMotion,
            widen = { widen.value },
            give = { give.value },
            onNaturalWidth = { toolbarNatural.intValue = it },
            // What the screens pad for: the toolbar and below, never the card (it floats over them
            // like a snackbar, so docking doesn't relayout every screen)
            onHeight = { onBarHeight(it + belowToolbar) }
        )
    }
}

/**
 * The card docked on the toolbar. In layout it is its content's size plus the gap below; drawn,
 * it slides up out of the toolbar's top edge as if from a slot, springing a little past its place
 * before it settles, and slides back down into it on the way out. It is as wide as the toolbar
 * on every frame, while its content is laid out at the full width and revealed from the middle,
 * so nothing reflows while the toolbar widens.
 */
@Composable
private fun DockCard(
    hazeState: HazeState?,
    pull: Animatable<Float, AnimationVector1D>,
    onSwipedAway: () -> Unit,
    natural: () -> Int,
    widen: () -> Float,
    grow: () -> Float,
    reducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (hazeState != null) scheme.primaryContainer.copy(alpha = 0.85f) else scheme.primaryContainer
    val blur = HazeBlurStyle.Material3()
    val motion = LocalMotionScheme.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val currentOnSwipedAway by rememberUpdatedState(onSwipedAway)
    Box(
        Modifier
            .widthIn(max = MaxDockedWidth)
            // The slot: nothing of the card shows below the toolbar's top edge, so it rises out
            // of the toolbar and slides back into it rather than appearing in mid-air (above,
            // room is left for it to spring up past its place)
            .drawWithContent {
                clipRect(left = -size.width, top = -size.height, right = size.width * 2, bottom = size.height) {
                    this@drawWithContent.drawContent()
                }
            }
            // The swipe for screen readers
            .semantics {
                customActions = listOf(CustomAccessibilityAction("Dismiss") { currentOnSwipedAway(); true })
            }
            // Swipe down to dismiss: the card follows the finger down (an upward pull only
            // stretches a little); let go past a good part of its height, or flick it, and it
            // slides on down behind the toolbar and leaves, otherwise it springs back
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var raw = 0f
                var gone = false
                detectVerticalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        raw = pull.value
                        gone = false
                    },
                    onVerticalDrag = { change, amount ->
                        if (gone) return@detectVerticalDragGestures
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw += amount
                        val shown = if (raw >= 0f) raw else raw * PullUpResistance
                        scope.launch { pull.snapTo(shown) }
                    },
                    onDragEnd = {
                        if (gone) return@detectVerticalDragGestures
                        val velocity = tracker.calculateVelocity().y
                        val far = pull.value > size.height * SwipeAwayFraction
                        val flung = velocity > SwipeAwayVelocity.toPx()
                        scope.launch {
                            if ((far || flung) && velocity > -SwipeAwayVelocity.toPx()) {
                                gone = true
                                currentOnSwipedAway()
                                pull.animateTo(size.height.toFloat(), motion.fastPage, initialVelocity = velocity.coerceAtLeast(0f))
                            } else {
                                pull.animateTo(0f, motion.fastSpatial, initialVelocity = velocity)
                            }
                        }
                    },
                    onDragCancel = { scope.launch { pull.animateTo(0f, motion.fastSpatial) } }
                )
            }
            .graphicsLayer {
                val g = grow()
                val cardHeight = size.height - DockGap.toPx()
                val outer = OuterCorner.toPx()
                val inner = InnerCorner.toPx()
                shape = GenericShape { s, _ ->
                    addRoundRect(
                        RoundRect(
                            left = 0f, top = 0f, right = s.width, bottom = cardHeight,
                            topLeftCornerRadius = CornerRadius(outer),
                            topRightCornerRadius = CornerRadius(outer),
                            bottomRightCornerRadius = CornerRadius(inner),
                            bottomLeftCornerRadius = CornerRadius(inner)
                        )
                    )
                }
                clip = true
                if (reducedMotion) {
                    alpha = g.coerceIn(0f, 1f)
                    translationY = pull.value
                } else {
                    // Out of the slot and back in: at 0 it sits wholly inside the toolbar, and the
                    // spring carries it a little past its place before it settles
                    translationY = (1f - g) * size.height + pull.value
                    alpha = (g / CardFadeZone).coerceIn(0f, 1f)
                }
                // Pulled down, it fades as it goes into the toolbar
                if (pull.value > 0f) alpha *= 1f - (pull.value / size.height).coerceIn(0f, 1f)
            }
            .glass(hazeState, blur)
            .drawBehind { drawRect(tint, size = size.copy(height = size.height - DockGap.toPx())) }
            // Last, so the clip, glass and tint above are all sized to it: as wide as the toolbar
            // on every frame, its content laid out at the full width and revealed from the middle
            .layout { measurable, constraints ->
                val full = constraints.maxWidth
                // The toolbar's own formula, so the two match on every frame of the widening
                val target = maxOf(natural(), (full * widen()).roundToInt()).coerceIn(0, full).takeIf { it > 0 } ?: full
                val placeable = measurable.measure(constraints.copy(minWidth = full, maxWidth = full))
                layout(target, placeable.height) {
                    placeable.placeRelative((target - full) / 2, 0)
                }
            }
    ) {
        Box(Modifier.padding(bottom = DockGap)) {
            CompositionLocalProvider(LocalContentColor provides scheme.onPrimaryContainer, content = content)
        }
    }
}

@Composable
private fun Toolbar(
    items: List<NavDestination>,
    selectedIndex: Int,
    pagePosition: () -> Float,
    onSelect: (Int) -> Unit,
    hazeState: HazeState?,
    reducedMotion: Boolean,
    widen: () -> Float,
    give: () -> Float,
    onNaturalWidth: (Int) -> Unit,
    onHeight: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (hazeState != null) scheme.surfaceContainer.copy(alpha = 0.78f) else scheme.surfaceContainer
    val blur = HazeBlurStyle.Material3()
    val edge = scheme.outlineVariant.copy(alpha = 0.3f)
    val indicatorColor = scheme.primary
    val selectedContentColor = scheme.onPrimary
    // The indicator rides the pager itself: it moves with the finger and stops exactly when the
    // page does, with no spring of its own to trail, overshoot or wobble on afterwards
    val currentPagePosition by rememberUpdatedState(pagePosition)
    // Where each item sits in the row, and the spare width each one got, for the indicator
    val bounds = remember(items.size) { mutableStateListOf<Rect>().apply { repeat(items.size) { add(Rect.Zero) } } }
    val spare = remember { mutableFloatStateOf(0f) }

    // The most a label may take, so the selected item and the other icons always fit
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val labelMax = (minOf(screenWidth, MaxDockedWidth) - EdgeMargin * 2 - ToolbarPadding * 2 -
        (ItemPadding * 2 + IconSize) * items.size - LabelGap).coerceIn(24.dp, 140.dp)

    Box(
        Modifier
            .widthIn(max = MaxDockedWidth)
            // Alone: as wide as the items. Docked: grows to the full width, the items spreading out.
            .layout { measurable, constraints ->
                val full = constraints.maxWidth
                val min = (full * widen()).roundToInt().coerceIn(0, full)
                val placeable = measurable.measure(constraints.copy(minWidth = min, maxWidth = full))
                onHeight(placeable.height)
                layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
            }
            .graphicsLayer {
                val w = widen().coerceIn(0f, 1f)
                shape = toolbarShape(lerp(OuterCorner.toPx(), InnerCorner.toPx(), w), OuterCorner.toPx())
                clip = true
                // Recoils as it pushes a card up, dips as it swallows one
                val g = give()
                scaleY = 1f - 0.06f * g
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .glass(hazeState, blur)
            .drawBehind {
                drawRect(tint)
                // Hairline so the glass edge reads on a light theme; half of it is clipped away
                val top = lerp(OuterCorner.toPx(), InnerCorner.toPx(), widen().coerceIn(0f, 1f))
                val outline = toolbarShape(top, OuterCorner.toPx()).createOutline(size, layoutDirection, this)
                drawOutline(outline, color = edge, style = Stroke(width = 2.dp.toPx()))
            }
            .padding(ToolbarPadding),
        propagateMinConstraints = true
    ) {
        val paddingPx = with(androidx.compose.ui.platform.LocalDensity.current) { (ToolbarPadding * 2).roundToPx() }
        SpreadRow(
            onSpare = { share, natural ->
                spare.floatValue = share
                onNaturalWidth(natural + paddingPx)
            },
            modifier = Modifier
                .selectableGroup()
                // Own layer, so the indicator can recolor only the pixels it covers
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val growth = minOf(spare.floatValue, IndicatorMaxGrowth.toPx())
                    val rect = indicatorRect(
                        at = currentPagePosition(),
                        rest = { i -> bounds[i].let { Rect(it.left - growth / 2, it.top, it.right + growth / 2, it.bottom) } },
                        count = items.size,
                        area = size,
                        reducedMotion = reducedMotion
                    ) ?: return@drawWithContent
                    val radius = CornerRadius(rect.height / 2)
                    drawRoundRect(selectedContentColor, rect.topLeft, rect.size, radius, blendMode = BlendMode.SrcAtop)
                    drawRoundRect(indicatorColor, rect.topLeft, rect.size, radius, blendMode = BlendMode.DstOver)
                }
        ) {
            items.forEachIndexed { index, item ->
                NavItem(
                    item = item,
                    selected = index == selectedIndex,
                    indicatorHere = { abs(currentPagePosition() - index) < LabelArrival },
                    onClick = { onSelect(index) },
                    labelMax = labelMax,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.onPlaced { coords ->
                        val b = coords.boundsInParent()
                        if (bounds[index] != b) bounds[index] = b
                    }
                )
            }
        }
    }
}

/**
 * Lays its items out side by side at their own widths, then shares any width left over equally
 * between them, each item centered in its share. Alone the toolbar wraps its items, so there is
 * none; docked, the spare width grows with the toolbar and the items spread across it.
 */
@Composable
private fun SpreadRow(onSpare: (share: Float, natural: Int) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)) }
        val natural = placeables.sumOf { it.width }
        val width = maxOf(natural, constraints.minWidth).coerceAtMost(constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceAtLeast(constraints.minHeight)
        val share = if (placeables.isEmpty()) 0f else (width - natural).coerceAtLeast(0) / placeables.size.toFloat()
        onSpare(share, natural)
        layout(width, height) {
            var x = 0f
            placeables.forEach { p ->
                val cell = p.width + share
                p.placeRelative((x + (cell - p.width) / 2f).roundToInt(), (height - p.height) / 2)
                x += cell
            }
        }
    }
}

/**
 * One item: its icon, and beside it the label once the indicator has reached it. Icon and label
 * are drawn in onSurfaceVariant; the toolbar turns whatever the indicator covers onPrimary.
 */
@Composable
private fun NavItem(
    item: NavDestination,
    selected: Boolean,
    indicatorHere: () -> Boolean,
    onClick: () -> Unit,
    labelMax: Dp,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    // Each selection (and each tap on the selected item) plays the icon's signature move
    var signature by remember { mutableIntStateOf(0) }
    var wasSelected by remember { mutableStateOf(selected) }
    if (selected != wasSelected) {
        if (selected) signature++
        wasSelected = selected
    }
    // The label shows where the indicator is, so it arrives with the pill rather than ahead of it
    val currentIndicatorHere by rememberUpdatedState(indicatorHere)
    val showLabel by remember { derivedStateOf { currentIndicatorHere() } }

    Row(
        modifier
            .height(ItemHeight)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = {
                    if (selected) signature++
                    onClick()
                }
            )
            .clearAndSetSemantics { contentDescription = item.label }
            .padding(horizontal = ItemPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavIcon(item, selected, signature, interactionSource, reducedMotion)
        AnimatedVisibility(
            visible = showLabel,
            enter = if (reducedMotion) {
                fadeIn(motion.fastEffects)
            } else {
                expandHorizontally(motion.fastPageSpec<IntSize>(), expandFrom = Alignment.Start) +
                    fadeIn(motion.fastEffects)
            },
            exit = if (reducedMotion) {
                fadeOut(motion.fastEffects)
            } else {
                shrinkHorizontally(motion.fastPageSpec<IntSize>(), shrinkTowards = Alignment.Start) +
                    fadeOut(motion.fastEffects)
            }
        ) {
            Row {
                Spacer(Modifier.width(LabelGap))
                CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                    NavLabel(
                        item.label,
                        Modifier.widthIn(max = labelMax),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

/**
 * The icon: outlined at rest, filled when selected (crossfading on an effects spring). It
 * squishes while pressed and bounces back, and on each new [signature] it plays its
 * [NavIconMotion].
 */
@Composable
private fun NavIcon(
    item: NavDestination,
    selected: Boolean,
    signature: Int,
    interactionSource: MutableInteractionSource,
    reducedMotion: Boolean
) {
    val motion = LocalMotionScheme.current
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant

    val filled by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (reducedMotion) motion.fastEffects else motion.defaultEffects,
        label = "navIconFill"
    )

    // Squish while pressed, bounce back on release (also for a tap on the selected item)
    val pressScale = remember { Animatable(1f) }
    LaunchedEffect(interactionSource, reducedMotion) {
        if (reducedMotion) {
            pressScale.snapTo(1f)
            return@LaunchedEffect
        }
        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressScale.animateTo(PressedScale, motion.fastSpatial)
                is PressInteraction.Release -> {
                    // A tap shorter than a frame or two never got squished: kick it instead
                    val kick = if (pressScale.value > 0.95f) TapImpulse else pressScale.velocity
                    pressScale.animateTo(1f, motion.fastSpatial, initialVelocity = kick)
                }
                is PressInteraction.Cancel -> pressScale.animateTo(1f, motion.fastSpatial)
            }
        }
    }

    // The signature move: a swing (degrees), a pop (scale), or a turn (degrees, accumulating)
    val swing = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(signature) {
        if (signature == 0 || reducedMotion) return@LaunchedEffect
        when (item.motion) {
            NavIconMotion.Sweep -> {
                swing.snapTo(SweepAngle)
                swing.animateTo(0f, motion.fastPage)
            }
            NavIconMotion.Pop -> pop.animateTo(1f, motion.fastPage, initialVelocity = PopVelocity)
            NavIconMotion.Spin -> turn.animateTo(turn.targetValue + SpinStep, motion.fastPage)
        }
    }

    Box(
        Modifier.graphicsLayer {
            val s = pressScale.value * pop.value
            scaleX = s
            scaleY = s
            rotationZ = swing.value + turn.value
            // The broom swings from its handle; everything else turns about its middle
            transformOrigin = if (item.motion == NavIconMotion.Sweep) TransformOrigin(0.5f, 0.1f) else TransformOrigin.Center
        }
    ) {
        Icon(
            painterResource(item.icon),
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier
                .size(IconSize)
                .graphicsLayer { alpha = 1f - filled }
        )
        Icon(
            painterResource(item.iconSelected),
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier
                .size(IconSize)
                .graphicsLayer { alpha = filled }
        )
    }
}

/**
 * Where the indicator is drawn: between the [rest] rects of the items either side of [at],
 * stretched along its travel and flattened while between items (the stretch comes from where it
 * is, so it is round again the moment it arrives). It never leaves [area]: at an end of the
 * toolbar it squashes against the edge instead of being cut off.
 */
private fun indicatorRect(
    at: Float,
    rest: (Int) -> Rect,
    count: Int,
    area: Size,
    reducedMotion: Boolean
): Rect? {
    if (count == 0) return null
    val last = count - 1
    val clamped = at.coerceIn(0f, last.toFloat())
    val i0 = floor(clamped).toInt().coerceIn(0, last)
    val i1 = (i0 + 1).coerceAtMost(last)
    val r0 = rest(i0)
    val r1 = rest(i1)
    if (r0.width <= 0f || r1.width <= 0f) return null
    val f = clamped - i0
    val center = Offset(lerp(r0.center.x, r1.center.x, f), lerp(r0.center.y, r1.center.y, f))
    var width = lerp(r0.width, r1.width, f)
    var height = lerp(r0.height, r1.height, f)

    if (!reducedMotion) {
        val stretch = 1f - abs(2f * f - 1f)
        width *= 1f + IndicatorMaxStretch * stretch
        height *= 1f - IndicatorMaxSquash * stretch
    }

    // Squash against the ends rather than poke out of the toolbar
    val left = (center.x - width / 2).coerceAtLeast(0f)
    val right = (center.x + width / 2).coerceAtMost(area.width)
    val top = (center.y - height / 2).coerceAtLeast(0f)
    val bottom = (center.y + height / 2).coerceAtMost(area.height)
    if (right - left <= 0f) return null
    return Rect(left, top, right, bottom)
}

private fun toolbarShape(top: Float, bottom: Float) = RoundedCornerShape(
    topStart = CornerSize(top),
    topEnd = CornerSize(top),
    bottomEnd = CornerSize(bottom),
    bottomStart = CornerSize(bottom)
)

/** Frosted glass of the screens beneath; nothing (the opaque tint carries it) without a blur source. */
private fun Modifier.glass(hazeState: HazeState?, style: HazeBlurStyle): Modifier =
    if (hazeState == null) {
        this
    } else {
        hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = style,
            performanceMode = HazePerformanceMode.Performance
        )
    }
