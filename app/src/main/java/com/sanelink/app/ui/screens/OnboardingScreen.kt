package com.sanelink.app.ui.screens

import com.sanelink.app.edition.Edition
import com.sanelink.app.edition.LogModeAccess
import androidx.compose.ui.graphics.CompositingStrategy
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.R
import com.sanelink.app.service.SaneLinkTileService
import com.sanelink.app.ui.components.DomainMonogram
import com.sanelink.app.ui.components.ExpressiveSwitch
import com.sanelink.app.ui.components.ExpressiveTactileButton
import com.sanelink.app.ui.components.GuideRow
import com.sanelink.app.ui.components.SaneStamp
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.MorphingShape
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.cappedSp
import com.sanelink.app.ui.components.cappedTextSize
import com.sanelink.app.ui.components.drawMorph
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.monogramNotch
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.SaneLinkMotionScheme
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rollTransition
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val PAGE_COUNT = 4
private val MAX_BLOB = 300.dp

/** True on short screens: titles and the big word shrink a step so every page fits. */
private val LocalCompactOnboarding = staticCompositionLocalOf { false }
private val COMPACT_HEIGHT = 720.dp

private const val BURST_MILLIS = 460

/** The guide's back-of-the-sheet stage shape turns with a page's moment, then rests at 0. */
private const val POSE_TURN = 60f

/**
 * First-run welcome guide: what SaneLink does, the ways to use it, automatic cleaning, and
 * privacy. Each page is a stage on the background, where one library shape morphs as the pages
 * are swiped and acts out the page's moment, over one raised sheet that holds the page's words
 * and rows.
 *
 * [onFinish] gets true when the user asked SaneLink to clean automatically, so the caller
 * can open the Auto-Sanitize setup next.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(onFinish: (setUpAutoClean: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    var wantsAutoClean by rememberSaveable { mutableStateOf(false) }
    val isLastPage = pagerState.currentPage == PAGE_COUNT - 1

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1, animationSpec = motion.defaultPageSpec())
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.drop(1).collect { context.performClickHapticIfEnabled() }
    }

    // Height (px) of each page's stage, which is also where its sheet starts
    val heroHeights = remember { mutableStateListOf(*Array(PAGE_COUNT) { 0f }) }
    // Measured apart from the heights: a stage squeezed to 0 (big text) is still measured
    val stageMeasured = remember { mutableStateListOf(*Array(PAGE_COUNT) { false }) }
    // Every page stays composed, so the lazy page's loop must know when it can be seen
    val lazyOnScreen by remember { derivedStateOf { abs(pagerState.position() - 2) < 1f } }
    // The bar draws over the sheet, so each page reserves its measured height (without the
    // navigation bar, which the sheet pads for itself)
    var barHeightPx by remember { mutableIntStateOf(0) }
    var demoClean by remember { mutableStateOf(false) }
    var shownWay by rememberSaveable { mutableIntStateOf(0) }
    var tileAdded by rememberSaveable { mutableStateOf(false) }

    // The stage's rest poses only change while nothing is being dragged, so the shape never
    // pops under the finger
    var restOn0 by remember { mutableStateOf(false) }
    var restOn2 by remember { mutableStateOf(wantsAutoClean) }
    LaunchedEffect(demoClean, wantsAutoClean, pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) {
            restOn0 = demoClean
            restOn2 = wantsAutoClean
        }
    }
    val pose0 = remember { BlobPose(0f) }
    val pose2 = remember { BlobPose(if (restOn2) 1f else 0f) }
    LaunchedEffect(restOn0) {
        pose0.go(restOn0, pagerState.settledPage == 0 && !pagerState.isScrollInProgress && !reducedMotion, motion)
    }
    LaunchedEffect(restOn2) {
        pose2.go(restOn2, pagerState.settledPage == 2 && !pagerState.isScrollInProgress && !reducedMotion, motion)
    }

    // The way dial: the shown way's leaf rides to the top by the shortest way round
    val dialTurn = remember { Animatable(wayAngle(shownWay)) }
    LaunchedEffect(shownWay) {
        val target = wayAngle(shownWay)
        if (reducedMotion) {
            dialTurn.snapTo(target)
            return@LaunchedEffect
        }
        val delta = ((target - dialTurn.value) % 360f + 540f) % 360f - 180f
        dialTurn.animateTo(dialTurn.value + delta, motion.defaultSpatial)
        // Clover4Leaf repeats every 90°, so dropping whole turns can't be seen
        dialTurn.snapTo(normalizeAngle(dialTurn.value))
    }

    // The privacy seal clicks one notch home on every arrival (VerySunny repeats every 45°)
    val sealTurn = remember { Animatable(0f) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage == 3 && !reducedMotion) {
            sealTurn.snapTo(0f)
            sealTurn.animateTo(45f, motion.defaultSpatial)
            sealTurn.snapTo(0f)
        }
    }

    // A drag starting mid-moment lands every pose where it's headed first
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.filter { it }.collect {
            pose0.settle(restOn0)
            pose2.settle(restOn2)
            sealTurn.snapTo(0f)
        }
    }

    val c0 = animateColorAsState(
        if (restOn0) scheme.primaryContainer else scheme.surfaceContainerHighest,
        motion.defaultColorEffects,
        label = "blobColor0"
    )
    val c2 = animateColorAsState(
        if (restOn2) scheme.primaryContainer else scheme.surfaceContainerHighest,
        motion.defaultColorEffects,
        label = "blobColor2"
    )
    val waysColor = scheme.secondaryContainer
    val sealColor = scheme.primaryContainer
    val restPolygons = remember(restOn0, restOn2) {
        listOf(
            if (restOn0) MaterialShapes.Cookie12Sided else MaterialShapes.Boom,
            MaterialShapes.Clover4Leaf,
            if (restOn2) MaterialShapes.Cookie12Sided else MaterialShapes.Puffy,
            MaterialShapes.VerySunny
        )
    }
    // Each page's shapes scaled so they stay inside their square at any turn: the clover's
    // leaves, turned onto the axes, would otherwise reach well past it
    val pageFits = remember {
        listOf(
            fitInSquare(MaterialShapes.Boom, MaterialShapes.Cookie12Sided),
            fitInSquare(MaterialShapes.Clover4Leaf),
            fitInSquare(MaterialShapes.Puffy, MaterialShapes.Cookie12Sided),
            fitInSquare(MaterialShapes.VerySunny)
        )
    }
    val poseMorphs = remember {
        listOf(
            Morph(MaterialShapes.Boom, MaterialShapes.Cookie12Sided),
            null,
            Morph(MaterialShapes.Puffy, MaterialShapes.Cookie12Sided),
            null
        )
    }
    // Turns the stage's clover so its leaves sit on the axes, where the dial's ways ride
    val cloverFix = remember { axisFix(MaterialShapes.Clover4Leaf) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        CompositionLocalProvider(LocalCompactOnboarding provides (maxHeight < COMPACT_HEIGHT)) {
            Column(Modifier.fillMaxSize()) {
                OnboardingTopBar(isLastPage = isLastPage, onSkip = { onFinish(wantsAutoClean) })
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // One sheet for every page, painted once: only its curved top moves between pages
                    Box(
                        Modifier
                            .fillMaxSize()
                            .listSheet(
                                top = { guideSheetTop(heroHeights, stageMeasured, pagerState.position()) },
                                color = scheme.surfaceContainerHigh
                            )
                    )
                    // Outside the pager, so it morphs rather than slides
                    MorphingBlob(
                        pagerState = pagerState,
                        heroHeightPx = { pagerState.lerpOver(heroHeights) },
                        restPolygons = restPolygons,
                        fits = pageFits,
                        poseMorphs = poseMorphs,
                        poses = listOf(pose0, null, pose2, null),
                        color = { i ->
                            when (i) {
                                0 -> c0.value
                                1 -> waysColor
                                2 -> c2.value
                                else -> sealColor
                            }
                        },
                        turn = { i ->
                            when (i) {
                                0 -> pose0.turn.value
                                1 -> (if (reducedMotion) 0f else dialTurn.value) + cloverFix
                                2 -> pose2.turn.value
                                else -> sealTurn.value
                            }
                        }
                    )
                    HorizontalPager(
                        state = pagerState,
                        // Every page stays laid out, so each stage height is known before it's swiped to
                        beyondViewportPageCount = PAGE_COUNT,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        GuidePage(
                            page = page,
                            pagerState = pagerState,
                            fit = pageFits[page],
                            onStageHeight = {
                                heroHeights[page] = it
                                stageMeasured[page] = true
                            },
                            barHeightPx = barHeightPx,
                            stage = { side ->
                                when (page) {
                                    0 -> BlobFace(clean = restOn0, side = side)
                                    1 -> WayDial(
                                        shownWay = shownWay,
                                        dialTurn = dialTurn,
                                        active = pagerState.settledPage == 1,
                                        side = side
                                    )
                                    2 -> LazyFace(on = restOn2, onScreen = lazyOnScreen, side = side)
                                    else -> SealShield(active = pagerState.settledPage == 3, side = side)
                                }
                            },
                            sheet = { gutter, rowWidth ->
                                val active = pagerState.settledPage == page
                                when (page) {
                                    0 -> WelcomeSheet(active = active, gutter = gutter, onCleanChanged = { demoClean = it })
                                    1 -> WaysSheet(
                                        shownWay = shownWay,
                                        onShow = { shownWay = it },
                                        tileAdded = tileAdded,
                                        onTileAdded = { tileAdded = true },
                                        gutter = gutter,
                                        rowWidth = rowWidth
                                    )
                                    2 -> LazySheet(
                                        active = active,
                                        on = wantsAutoClean,
                                        onToggle = { wantsAutoClean = !wantsAutoClean },
                                        gutter = gutter
                                    )
                                    else -> PrivacySheet(active = active, gutter = gutter)
                                }
                            }
                        )
                    }
                }
            }

            OnboardingBottomBar(
                pagerState = pagerState,
                isLastPage = isLastPage,
                finishLabel = if (wantsAutoClean) "Set up auto-clean" else "Get started",
                onNext = {
                    if (isLastPage) onFinish(wantsAutoClean)
                    else scope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = motion.defaultPageSpec())
                    }
                },
                onHeightChanged = { barHeightPx = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frame
// ---------------------------------------------------------------------------------------------

/** The dashboard's own bar, so "Get started" lands on the same title in the same spot. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnboardingTopBar(isLastPage: Boolean, onSkip: () -> Unit) {
    val motion = LocalMotionScheme.current
    val background = MaterialTheme.colorScheme.background
    CenterAlignedTopAppBar(
        // No title: the pages speak for themselves; the bar only carries Skip
        title = {},
        actions = {
            // Stays in the layout on the last page, so the title never shifts
            val alpha by animateFloatAsState(if (isLastPage) 0f else 1f, motion.fastEffects, label = "skipAlpha")
            TextButton(
                onClick = onSkip,
                enabled = !isLastPage,
                modifier = Modifier
                    .graphicsLayer { this.alpha = alpha }
                    .then(if (isLastPage) Modifier.clearAndSetSemantics {} else Modifier)
            ) {
                Text("Skip", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = background,
            scrolledContainerColor = background
        )
    )
}

/**
 * One page: the stage (the space the sheet leaves, where the shape and its art sit) over the
 * page's part of the sheet, which scrolls when it can't fit. Pages that aren't showing are
 * hidden from TalkBack.
 */
@Composable
private fun GuidePage(
    page: Int,
    pagerState: PagerState,
    fit: Float,
    onStageHeight: (Float) -> Unit,
    barHeightPx: Int,
    stage: @Composable BoxScope.(side: Dp) -> Unit,
    sheet: @Composable ColumnScope.(gutter: Dp, rowWidth: Dp) -> Unit
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .then(if (page != pagerState.settledPage) Modifier.clearAndSetSemantics {} else Modifier)
    ) {
        val stageMin = if (LocalDensity.current.fontScale < 1.3f) 120.dp else 0.dp
        val gutter = if (maxWidth < 340.dp) 12.dp else 16.dp
        val rowWidth = maxWidth - gutter * 2
        val sheetMax = (maxHeight - stageMin).coerceAtLeast(0.dp)
        val density = LocalDensity.current
        val barReserve = if (barHeightPx > 0) with(density) { barHeightPx.toDp() } else BAR_RESERVE
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { onStageHeight(it.height.toFloat()) }
                    .graphicsLayer {
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        // Fades and shrinks away by mid-swipe, so two pages' art never overlap
                        val visibility = (1f - abs(pageOffset) * 2.2f).coerceIn(0f, 1f)
                        translationX = pageOffset * size.width * 0.5f
                        alpha = visibility
                        scaleX = 0.85f + 0.15f * visibility
                        scaleY = 0.85f + 0.15f * visibility
                    }
            ) {
                BlobSized(fit, stage)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMax)
                    .verticalScroll(rememberScrollState())
                    .padding(top = ListSheetLead + 4.dp)
                    .padding(bottom = barReserve)
                    .navigationBarsPadding()
            ) {
                sheet(gutter, rowWidth)
            }
        }
    }
}

/** Gives [content] the side of the stage shape, worked out the same way the shape is sized. */
@Composable
private fun BlobSized(fit: Float, content: @Composable BoxScope.(side: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // The page's art sits on the shape, so it shrinks with it
        val side = (min(maxHeight * 0.92f, MAX_BLOB) * fit).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .size(side)
                .graphicsLayer {
                    alpha = blobAlpha(side)
                    // Faded without an offscreen buffer, which would cut off anything past the box
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            content(side)
        }
    }
}

/** A stage shape's opacity at side [side]: whole from 88dp, faded out below 56dp. */
private fun blobAlpha(side: Dp): Float = ((side - 56.dp) / 32.dp).coerceIn(0f, 1f)

/**
 * How much to scale [shapes] (normalized to the unit square) so that, turned to any angle,
 * they still fit their square: half the side over their furthest point from the center.
 */
internal fun fitInSquare(vararg shapes: RoundedPolygon): Float {
    var reach = 0.5f
    for (shape in shapes) {
        // The middle of its bounds: where the drawing centers it
        val bounds = shape.calculateBounds()
        val cx = (bounds[0] + bounds[2]) / 2f
        val cy = (bounds[1] + bounds[3]) / 2f
        for (c in shape.cubics) {
            for (i in 0..8) {
                val t = i / 8f
                val u = 1f - t
                val x = u * u * u * c.anchor0X + 3 * u * u * t * c.control0X + 3 * u * t * t * c.control1X + t * t * t * c.anchor1X
                val y = u * u * u * c.anchor0Y + 3 * u * u * t * c.control0Y + 3 * u * t * t * c.control1Y + t * t * t * c.anchor1Y
                reach = kotlin.math.max(reach, kotlin.math.hypot(x - cx, y - cy))
            }
        }
    }
    return 0.5f / reach
}

/** What each page reserves under its sheet for the bar until the bar has been measured. */
private val BAR_RESERVE = 96.dp

/** [values] (one per page) at the pager's current position, blended mid-swipe. Read it only while drawing or laying out. */
private fun PagerState.lerpOver(values: List<Float>): Float = lerpAtPosition(values, position())

/** [values] (one per page) at pager [position], blended between the two pages it lies between. */
internal fun lerpAtPosition(values: List<Float>, position: Float): Float {
    if (values.isEmpty()) return 0f
    val last = values.size - 1
    val clamped = position.coerceIn(0f, last.toFloat())
    val index = floor(clamped).toInt()
    val next = (index + 1).coerceAtMost(last)
    val fraction = clamped - index
    return values[index] + (values[next] - values[index]) * fraction
}

/**
 * Where the guide's sheet starts at pager [position], or null until every page's stage has
 * been measured. A stage measured at 0 (big text squeezing it out) is a real top: the sheet
 * then starts at the very top rather than not being painted at all.
 */
internal fun guideSheetTop(heights: List<Float>, measured: List<Boolean>, position: Float): Float? =
    if (measured.isEmpty() || !measured.all { it }) null else lerpAtPosition(heights, position)

// ---------------------------------------------------------------------------------------------
// Stage shape
// ---------------------------------------------------------------------------------------------

/**
 * A page's stage pose: [progress] 0 is its "before" shape and 1 its "after" (Cookie12Sided),
 * and [turn] the extra spin that makes the change read as one motion. Both end at a rest
 * where the turn is 0 again.
 */
private class BlobPose(initial: Float) {
    val progress: Animatable<Float, AnimationVector1D> = Animatable(initial)
    val turn: Animatable<Float, AnimationVector1D> = Animatable(0f)

    suspend fun go(on: Boolean, animate: Boolean, motion: SaneLinkMotionScheme) {
        val target = if (on) 1f else 0f
        if (progress.value == target && turn.value == 0f) return
        if (!animate) {
            settle(on)
            return
        }
        coroutineScope {
            launch {
                if (on) {
                    turn.animateTo(POSE_TURN, motion.defaultSpatial)
                } else {
                    // Cookie12Sided repeats every 30°, so starting a turn back from 60° can't be seen
                    if (turn.value == 0f && progress.value >= 1f) turn.snapTo(POSE_TURN)
                    turn.animateTo(0f, motion.defaultSpatial)
                }
            }
            progress.animateTo(target, motion.slowSpatial)
        }
        // Landed on Cookie12Sided: 60° is the same pose as 0°
        if (on) turn.snapTo(0f)
    }

    suspend fun settle(on: Boolean) {
        progress.snapTo(if (on) 1f else 0f)
        turn.snapTo(0f)
    }
}

/**
 * Shape behind the stage art. Follows the pager position, so dragging between pages morphs
 * it from one page's shape to the next; at rest on a page with a [poses] entry it plays that
 * page's moment. Everything is read while laying out and drawing.
 */
@Composable
private fun MorphingBlob(
    pagerState: PagerState,
    heroHeightPx: () -> Float,
    restPolygons: List<RoundedPolygon>,
    fits: List<Float>,
    poseMorphs: List<Morph?>,
    poses: List<BlobPose?>,
    color: (Int) -> Color,
    turn: (Int) -> Float
) {
    val between = remember(restPolygons) { restPolygons.zipWithNext { a, b -> Morph(a, b) } }
    val path = remember { Path() }

    Box(
        modifier = Modifier
            // Sized and centered in the current stage (read at layout time, so swiping
            // between pages resizes it smoothly without recomposing)
            .layout { measurable, constraints ->
                val area = heroHeightPx()
                val side = kotlin.math.min(area * 0.92f, MAX_BLOB.toPx()).coerceAtLeast(0f).toInt()
                val placeable = measurable.measure(Constraints.fixed(side, side))
                layout(constraints.maxWidth, area.toInt().coerceAtLeast(0)) {
                    placeable.placeWithLayer((constraints.maxWidth - side) / 2, ((area - side) / 2).toInt()) {
                        // Too small to be a shape worth showing: fade it out. Without an offscreen
                        // buffer, so a turned shape is never cut off at the box's edges
                        alpha = blobAlpha(side.toDp())
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
            }
            .graphicsLayer {
                val position = pagerState.position()
                val index = floor(position).toInt().coerceAtMost(PAGE_COUNT - 2)
                val fraction = position - index
                rotationZ = turn(index) + (turn(index + 1) - turn(index)) * fraction
                val scale = fits[index] + (fits[index + 1] - fits[index]) * fraction
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val position = pagerState.position()
                val k = position.roundToInt()
                if (abs(position - k) < 0.001f) {
                    val pose = poses[k]
                    val poseMorph = poseMorphs[k]
                    if (pose != null && poseMorph != null) {
                        drawMorph(poseMorph, pose.progress.value.coerceIn(0f, 1f), path, color(k))
                    } else {
                        drawMorph(between[kotlin.math.min(k, between.size - 1)], if (k == PAGE_COUNT - 1) 1f else 0f, path, color(k))
                    }
                } else {
                    val index = floor(position).toInt().coerceAtMost(between.size - 1)
                    val fraction = position - index
                    drawMorph(between[index], fraction, path, lerp(color(index), color(index + 1), fraction))
                }
            }
    )
}

private fun PagerState.position(): Float =
    (currentPage + currentPageOffsetFraction).coerceIn(0f, (PAGE_COUNT - 1).toFloat())

/** Normalizes [degrees] into (−180, 180]. */
private fun normalizeAngle(degrees: Float): Float {
    var d = degrees % 360f
    if (d > 180f) d -= 360f
    if (d <= -180f) d += 360f
    return d
}

/** The dial turn that brings way [i]'s leaf (placed at −90° + 90°·i) to the top. */
private fun wayAngle(i: Int): Float = normalizeAngle(-90f * i)

/**
 * The turn (within ±45°) that puts a four-fold shape's farthest points, its leaves, on the axes.
 * Worked out from the shape itself, so the dial's ways sit on the leaves however the library
 * draws it.
 */
private fun axisFix(polygon: RoundedPolygon): Float {
    var best = -1f
    var angle = -90f
    polygon.cubics.forEach { c ->
        // The curve's midpoint: the very tip of a rounded leaf
        val x = (c.anchor0X + 3 * c.control0X + 3 * c.control1X + c.anchor1X) / 8f - polygon.centerX
        val y = (c.anchor0Y + 3 * c.control0Y + 3 * c.control1Y + c.anchor1Y) / 8f - polygon.centerY
        val d = x * x + y * y
        if (d > best) {
            best = d
            angle = (atan2(y, x) * 180f / PI.toFloat())
        }
    }
    val shift = ((angle + 90f) % 90f + 90f) % 90f
    val fix = if (shift <= 45f) -shift else 90f - shift
    return fix.roundToInt().toFloat()
}

// ---------------------------------------------------------------------------------------------
// Sheet head
// ---------------------------------------------------------------------------------------------

private enum class HeroEntrance { Pop, TiltDrop }

/**
 * A page's head on the sheet: the lead line and its huge [heroWord], read as one heading, and
 * an optional [subline].
 */
@Composable
private fun SheetHead(
    lead: AnnotatedString,
    gutter: Dp,
    heroWord: String? = null,
    entrance: HeroEntrance = HeroEntrance.Pop,
    heroTrim: Float = 0f,
    active: Boolean = false,
    subline: String? = null
) {
    val compact = LocalCompactOnboarding.current
    Column(Modifier.padding(start = gutter + 8.dp, end = gutter + 4.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(
                text = lead,
                style = TextStyle(
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight(900),
                    fontSize = cappedSp(if (compact) 32f else 38f),
                    lineHeight = cappedSp(if (compact) 36f else 42f),
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (heroWord != null) HeroWord(text = heroWord, active = active, entrance = entrance, trimRatio = heroTrim)
        }
        if (subline != null) {
            Text(
                text = subline,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** Plain lead text for a [SheetHead]. */
private fun lead(text: String) = AnnotatedString(text)

/**
 * The one huge, colored word on a page ("sane.", "lazy.") that plays its entrance every time
 * the page is reached: a pop, or a tilted drop that lands slightly askew. It fits one line,
 * shrinking a step at a time when narrow. [trimRatio] (of the size it lands at) comes off the
 * top: a word with no tall letters would otherwise leave a gap under the lead line.
 */
@Composable
private fun HeroWord(text: String, active: Boolean, entrance: HeroEntrance, trimRatio: Float) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val restingTilt = if (entrance == HeroEntrance.TiltDrop) -4f else 0f
    val scale = remember { Animatable(1f) }
    val tilt = remember { Animatable(restingTilt) }
    val drop = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (!active || reducedMotion) return@LaunchedEffect
        when (entrance) {
            HeroEntrance.Pop -> {
                scale.snapTo(0.6f)
                scale.animateTo(1f, motion.slowSpatial)
            }
            HeroEntrance.TiltDrop -> {
                tilt.snapTo(-14f)
                drop.snapTo(-40f)
                launch { drop.animateTo(0f, motion.defaultSpatial) }
                tilt.animateTo(restingTilt, motion.slowSpatial)
            }
        }
    }
    val compact = LocalCompactOnboarding.current
    val maxSize = cappedSp(if (compact) 64f else 80f)
    val minSize = if (maxSize.value < 40f) maxSize else 40.sp
    Text(
        text = text,
        style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), lineHeight = 1.em),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = maxSize),
        modifier = Modifier
            .then(
                if (trimRatio == 0f) Modifier else Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    // One line at a 1em line height: the height is the size the word landed at
                    val cut = (placeable.height * trimRatio).roundToInt().coerceIn(0, placeable.height)
                    layout(placeable.width, placeable.height - cut) { placeable.place(0, -cut) }
                }
            )
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = tilt.value
                translationY = drop.value * density
                transformOrigin = TransformOrigin(0f, 1f)
            }
    )
}

// ---------------------------------------------------------------------------------------------
// Page 1: Make your links sane.
// ---------------------------------------------------------------------------------------------

/** The dashboard hero's story on the stage: upset while the link is dirty, calm once clean. */
@Composable
private fun BlobFace(clean: Boolean, side: Dp) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = clean,
        transitionSpec = { motion.fadeThrough(reducedMotion) },
        contentAlignment = Alignment.Center,
        label = "blobFace"
    ) { isClean ->
        Icon(
            painter = painterResource(if (isClean) R.drawable.ic_sentiment_calm else R.drawable.ic_sentiment_extremely_dissatisfied),
            contentDescription = null,
            tint = if (isClean) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            modifier = Modifier.size(side * 0.4f)
        )
    }
}

@Composable
private fun WelcomeSheet(active: Boolean, gutter: Dp, onCleanChanged: (Boolean) -> Unit) {
    SheetHead(
        lead = lead("Make your links"),
        gutter = gutter,
        heroWord = "sane.",
        entrance = HeroEntrance.Pop,
        heroTrim = 30f / 80f,
        active = active,
        subline = "SaneLink cuts the trackers out of links and keeps what matters, like that timestamp."
    )
    Spacer(Modifier.height(16.dp))
    LinkDemo(active = active, gutter = gutter, onCleanChanged = onCleanChanged)
}

private enum class DemoTail { None, Amount, Stamp }

private const val DEMO_DESCRIPTION = "Example: youtu.be/a1B2c3?t=42&si=Xk29fQ&feature=share. " +
    "SaneLink removes the trackers si and feature and keeps youtu.be/a1B2c3?t=42."

/**
 * The welcome story on loop, as a Recent row: a link whose tracking parts light up and get
 * struck, then each bursts apart where it stands and the link closes the gap, keeping the part
 * that matters (the timestamp). The well turns into the clean link and the sane stamp lands.
 * Pauses while its page isn't showing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkDemo(active: Boolean, gutter: Dp, onCleanChanged: (Boolean) -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val compact = LocalCompactOnboarding.current
    // 0 plain, 1 trackers lit, 2 first bursts, 3 first gone + second bursts, 4 second gone, 5 clean
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        if (!active) {
            phase = 0
            return@LaunchedEffect
        }
        while (true) {
            phase = 0
            delay(1500)
            phase = 1
            delay(1100)
            phase = 2
            delay(BURST_MILLIS.toLong())
            phase = 3
            delay(BURST_MILLIS.toLong())
            phase = 4
            delay(450)
            phase = 5
            delay(2400)
        }
    }
    val clean = phase == 5
    val onClean by rememberUpdatedState(onCleanChanged)
    LaunchedEffect(clean) { onClean(clean) }

    // The monogram turns one notch when the link comes out clean, and back on the reset
    val demoNotch = remember { Animatable(0f) }
    var firstClean by remember { mutableStateOf(true) }
    LaunchedEffect(clean) {
        if (firstClean) {
            firstClean = false
            return@LaunchedEffect
        }
        if (reducedMotion) return@LaunchedEffect
        demoNotch.animateTo(if (clean) monogramNotch(DEMO_HOST) else 0f, motion.defaultSpatial)
    }
    val wellColor = animateColorAsState(
        if (clean) scheme.primaryContainer else scheme.surfaceContainer,
        motion.defaultColorEffects,
        label = "demoWell"
    )
    val linkColor = animateColorAsState(
        if (clean) scheme.onPrimaryContainer else scheme.onSurface,
        motion.defaultColorEffects,
        label = "demoLink"
    )
    val tail = when (phase) {
        0 -> DemoTail.None
        5 -> DemoTail.Stamp
        else -> DemoTail.Amount
    }
    val wellPad = if (compact) 12.dp else 16.dp
    val glide = remember { HeightGlide() }
    val glideScope = rememberCoroutineScope()

    // Background, not a clipped surface: the sparks fly past the well's edge
    Column(
        modifier = Modifier
            .padding(horizontal = gutter)
            .fillMaxWidth()
            .background(scheme.surfaceBright, RoundedCornerShape(28.dp))
            .clearAndSetSemantics { contentDescription = DEMO_DESCRIPTION }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            DomainMonogram(domain = DEMO_HOST, size = if (compact) 40.dp else 48.dp, turn = { demoNotch.value })
            Spacer(Modifier.width(14.dp))
            Text(
                text = DEMO_HOST,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(Modifier.widthIn(min = 44.dp), contentAlignment = Alignment.CenterEnd) {
                AnimatedContent(
                    targetState = tail,
                    transitionSpec = {
                        when {
                            reducedMotion -> motion.fadeThrough(true)
                            targetState == DemoTail.Stamp ->
                                (scaleIn(motion.fastSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.fastEffects)) togetherWith
                                    fadeOut(motion.fastEffects)
                            targetState == DemoTail.Amount -> motion.rollTransition(up = true, reducedMotion = false)
                            else -> motion.fadeThrough(false)
                        }
                    },
                    contentAlignment = Alignment.CenterEnd,
                    label = "demoTail"
                ) { shown ->
                    when (shown) {
                        DemoTail.None -> Spacer(Modifier.size(1.dp))
                        DemoTail.Amount -> Text(
                            text = "−2",
                            style = TextStyle(
                                fontFamily = DisplayNumberFont,
                                fontWeight = FontWeight(900),
                                fontSize = cappedSp(24f),
                                letterSpacing = (-0.5).sp
                            ),
                            color = scheme.tertiary,
                            maxLines = 1
                        )
                        DemoTail.Stamp -> SaneStamp()
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = wellPad, end = wellPad, bottom = wellPad)
                .fillMaxWidth()
                .drawBehind { drawRoundRect(wellColor.value, cornerRadius = CornerRadius(20.dp.toPx())) }
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)
        ) {
            Column {
                AnimatedContent(
                    targetState = clean,
                    transitionSpec = { motion.fadeThrough(reducedMotion) },
                    label = "demoWellLabel"
                ) { isClean ->
                    Text(
                        text = if (isClean) "Clean link" else "Before",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isClean) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                // Only the link's own height glides (calmly, no bounce), without clipping the sparks
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.glideHeight(glide, glideScope, motion)
                ) {
                    // The host and path are separate parts, so the link can break between them
                    LinkPart(DEMO_HOST, boldPrefix = DEMO_HOST, color = linkColor)
                    LinkPart("/a1B2c3", boldPrefix = null, color = linkColor)
                    LinkPart("?t=42", boldPrefix = null, color = linkColor)
                    TrackerPart("&si=Xk29fQ", lit = phase >= 1, bursting = phase >= 2, visible = phase < 3)
                    TrackerPart("&feature=share", lit = phase >= 1, bursting = phase >= 3, visible = phase < 4)
                }
            }
        }
    }
}

private const val DEMO_HOST = "youtu.be"

/** Animates a layout's height toward its content's, without clipping what draws past it. */
private class HeightGlide {
    val height = Animatable(-1f)
    var target = -1
}

private fun Modifier.glideHeight(glide: HeightGlide, scope: CoroutineScope, motion: SaneLinkMotionScheme): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        if (glide.target != placeable.height) {
            val first = glide.target < 0
            glide.target = placeable.height
            val to = placeable.height.toFloat()
            scope.launch { if (first) glide.height.snapTo(to) else glide.height.animateTo(to, motion.defaultPage) }
        }
        val h = glide.height.value.let { if (it < 0f) placeable.height else it.roundToInt() }
        layout(placeable.width, h.coerceAtLeast(0)) { placeable.place(0, 0) }
    }

/**
 * The demo link's parts never wrap inside themselves, so they grow with the font scale only up
 * to 1.5x: then the longest part still fits the well on a 308dp screen.
 */
private val demoPartStyle: TextStyle
    @Composable get() {
        val base = MaterialTheme.typography.titleSmall
        val fontScale = LocalDensity.current.fontScale
        return base.copy(
            fontFamily = GoogleSansCode,
            fontWeight = FontWeight.SemiBold,
            fontSize = base.fontSize.cappedTo(fontScale),
            lineHeight = base.lineHeight.cappedTo(fontScale)
        )
    }

private fun TextUnit.cappedTo(fontScale: Float): TextUnit =
    if (isSp) cappedTextSize(value, fontScale, DEMO_PART_SCALE_CAP).sp else this

private const val DEMO_PART_SCALE_CAP = 1.5f

@Composable
private fun LinkPart(text: String, boldPrefix: String?, color: State<Color>) {
    val shown = remember(text, boldPrefix) {
        buildAnnotatedString {
            if (boldPrefix != null && text.startsWith(boldPrefix)) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(boldPrefix) }
                append(text.removePrefix(boldPrefix))
            } else {
                append(text)
            }
        }
    }
    BasicText(
        text = shown,
        style = demoPartStyle,
        color = { color.value },
        softWrap = false,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

/** A spark thrown out when a tracker bursts: where it starts, where it heads, how big it is. */
private class Spark(val startX: Float, val startY: Float, val dirX: Float, val dirY: Float, val reach: Float, val radius: Float)

/**
 * A tracking part of the demo link. Looks like the rest of the link until [lit], then gets the
 * Recent rows' tracker highlighter and strike. When [bursting] it breaks into tracker-colored
 * sparks right where it is (no sliding away), and once not [visible] it collapses so the link
 * closes up.
 */
@Composable
private fun TrackerPart(text: String, lit: Boolean, bursting: Boolean, visible: Boolean) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val highlight = animateColorAsState(
        targetValue = if (lit) scheme.tertiaryContainer else scheme.tertiaryContainer.copy(alpha = 0f),
        // Lights up smoothly; on the loop's reset it simply starts plain again
        animationSpec = if (lit) motion.defaultColorEffects else snap(),
        label = "trackerHighlight"
    )
    val textColor = animateColorAsState(
        targetValue = if (lit) scheme.onTertiaryContainer else scheme.onSurface,
        animationSpec = if (lit) motion.defaultColorEffects else snap(),
        label = "trackerText"
    )
    val burst = remember { Animatable(0f) }
    LaunchedEffect(bursting) {
        if (bursting) burst.animateTo(1f, if (reducedMotion) motion.fastEffects else motion.slowEffects)
        else burst.snapTo(0f)
    }
    val sparks = remember(text) {
        val random = Random(text.hashCode())
        List(28) {
            val angle = random.nextFloat() * 2f * PI.toFloat()
            Spark(
                startX = random.nextFloat(),
                startY = 0.2f + random.nextFloat() * 0.6f,
                dirX = cos(angle),
                dirY = sin(angle),
                reach = 0.5f + random.nextFloat() * 0.9f,
                radius = 2f + random.nextFloat() * 3.5f
            )
        }
    }
    val sparkColors = listOf(scheme.tertiary, scheme.tertiaryContainer, scheme.onTertiaryContainer)
    val layerPaint = remember { Paint() }
    val style = demoPartStyle.copy(textDecoration = if (lit) TextDecoration.LineThrough else null)

    AnimatedVisibility(
        visible = visible,
        // Comes back at full size (growing sideways would re-wrap the link mid-animation)
        enter = fadeIn(motion.defaultEffects),
        exit = if (reducedMotion) fadeOut(motion.fastEffects)
        else shrinkHorizontally(motion.fastPageSpec()) + fadeOut(motion.fastEffects)
    ) {
        Box(
            modifier = Modifier.drawWithContent {
                val p = burst.value.coerceIn(0f, 1f)
                // Highlight and text swell a touch and vanish where they are
                val swell = if (reducedMotion) 1f else 1f + 0.12f * p
                val h = highlight.value
                scale(swell, swell) {
                    drawRoundRect(
                        color = h.copy(alpha = h.alpha * (1f - p)),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                }
                if (p < 1f) {
                    layerPaint.alpha = if (reducedMotion) 1f - p else (1f - p * 1.8f).coerceIn(0f, 1f)
                    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                    scale(swell, swell) { this@drawWithContent.drawContent() }
                    drawContext.canvas.restore()
                }
                // Sparks fly outward from where the text was
                if (!reducedMotion && p > 0f && p < 1f) {
                    val maxReach = 52.dp.toPx()
                    sparks.forEachIndexed { k, spark ->
                        val travel = maxReach * spark.reach * p
                        drawCircle(
                            color = sparkColors[k % sparkColors.size].copy(alpha = 1f - p),
                            radius = spark.radius.dp.toPx() * (1f - 0.5f * p),
                            center = Offset(
                                spark.startX * size.width + spark.dirX * travel,
                                spark.startY * size.height + spark.dirY * travel
                            )
                        )
                    }
                }
            }
        ) {
            BasicText(
                text = text,
                style = style,
                color = { textColor.value },
                softWrap = false,
                modifier = Modifier.padding(vertical = 2.dp, horizontal = 1.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Page 2: Clean links your way.
// ---------------------------------------------------------------------------------------------

private val WayIcons = listOf(R.drawable.ic_share, R.drawable.ic_text_fields, R.drawable.ic_cleaning_services, R.drawable.ic_content_copy)

/**
 * The links clover, carrying the four ways on its leaves. The shown way rides to the top and
 * fills in; on a small stage it's just the shown way's icon.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WayDial(shownWay: Int, dialTurn: Animatable<Float, AnimationVector1D>, active: Boolean, side: Dp) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    if (side < 200.dp) {
        AnimatedContent(
            targetState = shownWay,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            contentAlignment = Alignment.Center,
            modifier = Modifier.clearAndSetSemantics {},
            label = "wayIcon"
        ) { way ->
            Icon(
                painter = painterResource(WayIcons[way]),
                contentDescription = null,
                tint = scheme.onSecondaryContainer,
                modifier = Modifier.size(side * 0.36f)
            )
        }
        return
    }
    val pops = remember { List(4) { Animatable(1f) } }
    LaunchedEffect(active) {
        if (!active || reducedMotion) return@LaunchedEffect
        pops.forEachIndexed { i, pop ->
            launch {
                pop.snapTo(0.5f)
                delay(90L * i)
                pop.animateTo(1f, motion.fastSpatial)
            }
        }
    }
    Box(
        modifier = Modifier
            .size(side)
            .graphicsLayer { rotationZ = dialTurn.value }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        for (i in 0..3) {
            val shown = i == shownWay
            val badge by animateColorAsState(
                if (shown) scheme.secondary else scheme.surfaceBright,
                motion.defaultColorEffects,
                label = "dialBadge$i"
            )
            val glyph by animateColorAsState(
                if (shown) scheme.onSecondary else scheme.secondary,
                motion.defaultColorEffects,
                label = "dialGlyph$i"
            )
            MorphingShape(
                shape = if (shown) MaterialShapes.Clover4Leaf else MaterialShapes.Square,
                color = badge,
                turnDegrees = 45f,
                modifier = Modifier
                    .offset {
                        val radius = side.toPx() * 0.29f
                        val angle = (-90f + 90f * i) * PI.toFloat() / 180f
                        IntOffset((radius * cos(angle)).roundToInt(), (radius * sin(angle)).roundToInt())
                    }
                    .size(side * 0.2f)
                    .graphicsLayer {
                        scaleX = pops[i].value
                        scaleY = pops[i].value
                    }
            ) {
                Icon(
                    painter = painterResource(WayIcons[i]),
                    contentDescription = null,
                    tint = glyph,
                    modifier = Modifier
                        .size(side * 0.09f)
                        .graphicsLayer { rotationZ = -dialTurn.value }
                )
            }
        }
    }
}

@Composable
private fun WaysSheet(
    shownWay: Int,
    onShow: (Int) -> Unit,
    tileAdded: Boolean,
    onTileAdded: () -> Unit,
    gutter: Dp,
    rowWidth: Dp
) {
    val secondary = MaterialTheme.colorScheme.secondary
    SheetHead(
        lead = remember(secondary) {
            buildAnnotatedString {
                append("Clean links ")
                withStyle(SpanStyle(color = secondary)) { append("your way.") }
            }
        },
        gutter = gutter
    )
    Spacer(Modifier.height(16.dp))
    val narrow = LocalDensity.current.fontScale >= 1.6f || rowWidth < 300.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .padding(horizontal = gutter)
            .selectableGroup()
    ) {
        WayRow(0, shownWay == 0, onShow, "Share to SaneLink") { AnnotatedString("It cleans the link and copies it.") }
        WayRow(1, shownWay == 1, onShow, "Select text") { titleColor ->
            buildAnnotatedString {
                append("Tap ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = titleColor)) { append("“Clean Link”") }
                append(" in the menu or under ⋮")
            }
        }
        WayRow(
            2, shownWay == 2, onShow, "Quick Settings tile",
            trailing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                { AddTilePill(added = tileAdded, onAdded = onTileAdded) }
            } else null,
            trailingBelow = narrow
        ) { AnnotatedString("Cleans whatever you copied.") }
        WayRow(3, shownWay == 3, onShow, "Test & clean") { AnnotatedString("Paste a link on the dashboard.") }
    }
}

/**
 * One way in, as a tab: tapping it shows the way on the dial. The shown row fills
 * secondaryContainer and its badge becomes a miniature of the dial's filled leaf.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WayRow(
    index: Int,
    shown: Boolean,
    onShow: (Int) -> Unit,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    trailingBelow: Boolean = false,
    subline: (titleColor: Color) -> AnnotatedString
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val compact = LocalCompactOnboarding.current
    val interaction = remember { MutableInteractionSource() }
    val container = animateColorAsState(
        if (shown) scheme.secondaryContainer else scheme.surfaceBright,
        motion.defaultColorEffects,
        label = "wayRow"
    )
    val titleColor by animateColorAsState(
        if (shown) scheme.onSecondaryContainer else scheme.onSurface,
        motion.defaultColorEffects,
        label = "wayTitle"
    )
    val sublineColor by animateColorAsState(
        if (shown) scheme.onSecondaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
        motion.defaultColorEffects,
        label = "waySubline"
    )
    val badgeColor by animateColorAsState(
        if (shown) scheme.secondary else scheme.secondaryContainer,
        motion.defaultColorEffects,
        label = "wayBadge"
    )
    val glyphColor by animateColorAsState(
        if (shown) scheme.onSecondary else scheme.onSecondaryContainer,
        motion.defaultColorEffects,
        label = "wayGlyph"
    )
    val target = if (shown) scheme.onSecondaryContainer else scheme.onSurface
    GuideRow(
        index = index,
        count = 4,
        container = container,
        interaction = interaction,
        contentPadding = rowPadding(compact),
        action = Modifier
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClickLabel = "Show",
                role = Role.Tab
            ) {
                onShow(index)
                scope.launch { context.performClickHapticIfEnabled() }
            }
            .semantics { selected = shown }
    ) {
        MorphingShape(
            shape = if (shown) MaterialShapes.Clover4Leaf else MaterialShapes.Square,
            color = badgeColor,
            turnDegrees = 45f,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                painter = painterResource(WayIcons[index]),
                contentDescription = null,
                tint = glyphColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            Text(
                text = subline(target),
                style = MaterialTheme.typography.bodySmall,
                color = sublineColor
            )
            if (trailing != null && trailingBelow) {
                Box(Modifier.padding(top = 8.dp)) { trailing() }
            }
        }
        if (trailing != null && !trailingBelow) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

private fun rowPadding(compact: Boolean) =
    if (compact) PaddingValues(horizontal = 12.dp, vertical = 12.dp) else PaddingValues(horizontal = 16.dp, vertical = 14.dp)

/** One-tap "add the tile" on Android 13+. Optional: nothing waits on it. */
@Composable
private fun AddTilePill(added: Boolean, onAdded: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = added,
        transitionSpec = { motion.fadeThrough(reducedMotion) },
        contentAlignment = Alignment.CenterStart,
        label = "addTile"
    ) { isAdded ->
        if (isAdded) {
            SaneStamp(Modifier.semantics { contentDescription = "Tile added" })
        } else {
            PressableSurface(
                onClick = {
                    requestAddTile(context) {
                        onAdded()
                        scope.launch { context.performConfirmHapticIfEnabled() }
                    }
                },
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                restingCorner = 20,
                modifier = Modifier.semantics {
                    contentDescription = "Add Quick Settings tile"
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 14.dp)
                        .clearAndSetSemantics {}
                ) {
                    Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun requestAddTile(context: Context, onAdded: () -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val manager = context.getSystemService(StatusBarManager::class.java) ?: return
    runCatching {
        manager.requestAddTileService(
            ComponentName(context, SaneLinkTileService::class.java),
            context.getString(R.string.tile_label),
            AndroidIcon.createWithResource(context, R.drawable.ic_tile),
            context.mainExecutor
        ) { result ->
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
            ) {
                onAdded()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Page 3: Or just be lazy.
// ---------------------------------------------------------------------------------------------

/**
 * A very relaxed face on the stage, with z's drifting up while the page is [onScreen]; it
 * brightens once auto-clean is on.
 */
@Composable
private fun LazyFace(on: Boolean, onScreen: Boolean, side: Dp) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val tint by animateColorAsState(
        if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        motion.defaultColorEffects,
        label = "lazyFace"
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(R.drawable.ic_sentiment_calm),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(side * 0.4f)
        )
        if (onScreen && !reducedMotion) {
            // The one ambient loop, kept because "lazy" is the joke
            val transition = rememberInfiniteTransition(label = "zzz")
            for (i in 0..2) {
                val t = transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2400, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                        initialStartOffset = StartOffset(i * 800)
                    ),
                    label = "z$i"
                )
                Text(
                    text = "z",
                    style = TextStyle(
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight(900),
                        fontSize = with(density) { (side * (0.06f + 0.02f * i)).toSp() }
                    ),
                    color = tint,
                    modifier = Modifier
                        .offset {
                            val s = side.toPx()
                            IntOffset(
                                (s * (0.22f + 0.09f * t.value)).roundToInt(),
                                (s * (-0.14f - 0.23f * t.value)).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            val v = t.value
                            alpha = if (v < 0.2f) v / 0.2f else 1f - (v - 0.2f) / 0.8f
                            rotationZ = -12f + v * 10f
                        }
                )
            }
        }
    }
}

@Composable
private fun LazySheet(active: Boolean, on: Boolean, onToggle: () -> Unit, gutter: Dp) {
    SheetHead(
        lead = lead("Or just be"),
        gutter = gutter,
        heroWord = "lazy.",
        entrance = HeroEntrance.TiltDrop,
        active = active,
        subline = "Copy a link anywhere and SaneLink cleans it before you paste. No sharing, no tapping, nothing."
    )
    Spacer(Modifier.height(16.dp))
    Box(Modifier.padding(horizontal = gutter)) {
        AutoCleanRow(on = on, onToggle = onToggle)
    }
}

/** The hero-style switch row: a grey pillow off, a primary row with the sane cookie on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AutoCleanRow(on: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val compact = LocalCompactOnboarding.current
    val interaction = remember { MutableInteractionSource() }
    val container = animateColorAsState(
        if (on) scheme.primary else scheme.surfaceBright,
        motion.defaultColorEffects,
        label = "autoCleanRow"
    )
    val badgeColor by animateColorAsState(
        if (on) scheme.primaryContainer else scheme.surfaceContainerHighest,
        motion.defaultColorEffects,
        label = "autoCleanBadge"
    )
    val titleColor by animateColorAsState(
        if (on) scheme.onPrimary else scheme.onSurface,
        motion.defaultColorEffects,
        label = "autoCleanTitle"
    )
    GuideRow(
        index = 0,
        count = 1,
        container = container,
        interaction = interaction,
        squeezeCorner = 22.dp,
        contentPadding = rowPadding(compact),
        action = Modifier
            .toggleable(
                value = on,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Switch
            ) {
                onToggle()
                scope.launch {
                    if (it) context.performConfirmHapticIfEnabled() else context.performClickHapticIfEnabled()
                }
            }
            .semantics { stateDescription = if (on) "On" else "Off" }
    ) {
        MorphingShape(
            shape = if (on) MaterialShapes.Cookie12Sided else MaterialShapes.Puffy,
            color = badgeColor,
            turnDegrees = 60f,
            modifier = Modifier.size(if (compact) 40.dp else 48.dp)
        ) {
            AnimatedContent(
                targetState = on,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "autoCleanIcon"
            ) { isOn ->
                Icon(
                    painter = painterResource(if (isOn) R.drawable.ic_check else R.drawable.ic_auto_fix_high),
                    contentDescription = null,
                    tint = if (isOn) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Let SaneLink handle it",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            AnimatedContent(
                targetState = on,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "autoCleanSubline"
            ) { isOn ->
                Text(
                    text = when {
                        isOn -> "Deal. We'll set it up next."
                        Edition.lite -> "Uses Shizuku or device logs to notice copies. Turn it off anytime."
                        LogModeAccess.needsSignal -> "Uses Accessibility, Shizuku or device logs to notice copies. Turn it off anytime."
                        else -> "Uses Accessibility to notice copies. Turn it off anytime."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOn) scheme.onPrimary.copy(alpha = 0.82f) else scheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(
            checked = on,
            onCheckedChange = null,
            filledContainer = if (on) scheme.primary to scheme.onPrimary else null,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Page 4: Yours. Only yours.
// ---------------------------------------------------------------------------------------------

/** The shield on the seal, settling in when its page is reached. */
@Composable
private fun SealShield(active: Boolean, side: Dp) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active && !reducedMotion) {
            scale.snapTo(0.7f)
            scale.animateTo(1f, motion.slowSpatial)
        }
    }
    Icon(
        painter = painterResource(R.drawable.ic_shield),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .size(side * 0.32f)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
    )
}

private class PrivacyPoint(val icon: Int, val title: String, val body: String)

private val PrivacyPoints = listOf(
    PrivacyPoint(R.drawable.ic_shield, "No internet access", "SaneLink can't go online, by design."),
    PrivacyPoint(R.drawable.ic_sentiment_calm, "No analytics, no ads", "Nothing is counted or sent anywhere."),
    PrivacyPoint(R.drawable.ic_history, "History stays here", "Recent links never leave this phone.")
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrivacySheet(active: Boolean, gutter: Dp) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val compact = LocalCompactOnboarding.current
    val primary = scheme.primary
    SheetHead(
        lead = remember(primary) {
            buildAnnotatedString {
                append("Yours.\n")
                withStyle(SpanStyle(color = primary)) { append("Only yours.") }
            }
        },
        gutter = gutter
    )
    Spacer(Modifier.height(16.dp))

    // The badges seal one after another on every arrival
    val sealed = remember { mutableStateListOf(false, false, false) }
    LaunchedEffect(active) {
        if (!active) {
            for (i in sealed.indices) sealed[i] = false
            return@LaunchedEffect
        }
        if (reducedMotion) {
            for (i in sealed.indices) sealed[i] = true
            return@LaunchedEffect
        }
        repeat(sealed.size) {
            delay(if (it == 0) 200L else 120L)
            sealed[it] = true
        }
    }
    val rowColor = rememberUpdatedState(scheme.surfaceBright)
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.padding(horizontal = gutter)
    ) {
        PrivacyPoints.forEachIndexed { i, point ->
            val isSealed = sealed[i]
            val badge by animateColorAsState(
                if (isSealed) scheme.primaryContainer else scheme.surfaceContainerHighest,
                motion.defaultColorEffects,
                label = "seal$i"
            )
            val glyph by animateColorAsState(
                if (isSealed) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                motion.defaultColorEffects,
                label = "sealGlyph$i"
            )
            GuideRow(
                index = i,
                count = PrivacyPoints.size,
                container = rowColor,
                interaction = remember { MutableInteractionSource() },
                contentPadding = rowPadding(compact),
                action = Modifier.semantics(mergeDescendants = true) {}
            ) {
                MorphingShape(
                    shape = if (isSealed) MaterialShapes.Cookie12Sided else MaterialShapes.Circle,
                    color = badge,
                    turnDegrees = 60f,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(point.icon),
                        contentDescription = null,
                        tint = glyph,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = point.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                    Text(
                        text = point.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Bottom bar
// ---------------------------------------------------------------------------------------------

private val DOT = 8.dp
private val DOT_STRETCH = 20.dp
private val DOT_GAP = 6.dp

/**
 * Page dots on the left and the main button on the right, melting into the sheet above. On the
 * last page the dots step aside and the button stretches into a full-width [finishLabel].
 */
@Composable
private fun OnboardingBottomBar(
    pagerState: PagerState,
    isLastPage: Boolean,
    finishLabel: String,
    onNext: () -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val sheet = MaterialTheme.colorScheme.surfaceContainerHigh
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // Rows that scroll under the bar fade out instead of colliding with it
            .background(Brush.verticalGradient(0f to sheet.copy(alpha = 0f), 0.3f to sheet))
            .navigationBarsPadding()
            // Measured inside the navigation bar inset, which the pages pad for on their own
            .onSizeChanged { onHeightChanged(it.height) }
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 16.dp)
    ) {
        val buttonWidth by animateDpAsState(
            targetValue = if (isLastPage) maxWidth else 132.dp,
            animationSpec = motion.defaultPageSpec(),
            label = "nextWidth"
        )
        val dotsAlpha by animateFloatAsState(if (isLastPage) 0f else 1f, motion.fastEffects, label = "dotsAlpha")

        val dotIdle = MaterialTheme.colorScheme.outlineVariant
        val dotActive = MaterialTheme.colorScheme.primary
        val pageLabel = "Page ${pagerState.currentPage + 1} of $PAGE_COUNT"
        // The current page's dot stretches into a pill as the pager moves (drawn, not recomposed)
        Canvas(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = DOT * PAGE_COUNT + DOT_STRETCH + DOT_GAP * (PAGE_COUNT - 1), height = DOT)
                .graphicsLayer { alpha = dotsAlpha }
                .semantics { contentDescription = pageLabel }
        ) {
            val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val dot = DOT.toPx()
            var x = 0f
            repeat(PAGE_COUNT) { i ->
                val closeness = (1f - abs(position - i)).coerceIn(0f, 1f)
                val width = dot + DOT_STRETCH.toPx() * closeness
                drawRoundRect(
                    color = lerp(dotIdle, dotActive, closeness),
                    topLeft = Offset(x, 0f),
                    size = Size(width, dot),
                    cornerRadius = CornerRadius(dot / 2f)
                )
                x += width + DOT_GAP.toPx()
            }
        }

        ExpressiveTactileButton(
            onClick = onNext,
            filled = true,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(buttonWidth)
        ) {
            AnimatedContent(
                targetState = if (isLastPage) finishLabel else "Next",
                transitionSpec = { motion.rollTransition(up = true, reducedMotion = reducedMotion) },
                label = "nextLabel"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}
