package com.sanelink.app.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.delayed
import com.sanelink.app.ui.theme.pageTransition
import com.sanelink.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Page origins: the on-screen elements pages grow out of
// ---------------------------------------------------------------------------------------------

/** Where a page grows from: an element's window bounds, corner radius and container color. */
class PageOrigin(val bounds: Rect, val cornerRadius: Dp, val color: Color)

/**
 * Elements that can open a page, by key. Holds layout coordinates only (no snapshot state), so
 * scrolling a list of hundreds of registered cards costs nothing; bounds are read on demand.
 */
class PageOrigins {
    private class Entry(val owner: Any, val coordinates: LayoutCoordinates, val cornerRadius: Dp, val color: Color)

    private val entries = HashMap<String, Entry>()

    internal fun put(owner: Any, key: String, coordinates: LayoutCoordinates, cornerRadius: Dp, color: Color) {
        entries[key] = Entry(owner, coordinates, cornerRadius, color)
    }

    internal fun remove(owner: Any, key: String) {
        if (entries[key]?.owner === owner) entries.remove(key)
    }

    /** The element registered under [key], if it is still on screen. */
    fun resolve(key: String): PageOrigin? {
        val entry = entries[key] ?: return null
        if (!entry.coordinates.isAttached) return null
        val bounds = entry.coordinates.boundsInRoot()
        if (bounds.width < 1f || bounds.height < 1f) return null
        return PageOrigin(bounds, entry.cornerRadius, entry.color)
    }
}

val LocalPageOrigins = staticCompositionLocalOf { PageOrigins() }

/**
 * Marks this element as the origin of the page opened under [key]: the page grows out of it
 * (container transform) and shrinks back into it when closed.
 */
fun Modifier.pageOrigin(key: String, cornerRadius: Dp, color: Color): Modifier =
    this then PageOriginElement(key, cornerRadius, color)

private data class PageOriginElement(
    val key: String,
    val cornerRadius: Dp,
    val color: Color
) : ModifierNodeElement<PageOriginNode>() {
    override fun create() = PageOriginNode(key, cornerRadius, color)
    override fun update(node: PageOriginNode) {
        if (node.key != key) node.unregister()
        node.key = key
        node.cornerRadius = cornerRadius
        node.color = color
    }
}

private class PageOriginNode(
    var key: String,
    var cornerRadius: Dp,
    var color: Color
) : Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    // The registry this node last registered with, to unregister from on detach
    private var registry: PageOrigins? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val current = currentValueOf(LocalPageOrigins)
        if (current !== registry) unregister()
        registry = current
        current.put(this, key, coordinates, cornerRadius, color)
    }

    fun unregister() {
        registry?.remove(this, key)
    }

    override fun onDetach() {
        unregister()
        registry = null
    }
}

// ---------------------------------------------------------------------------------------------
// Page host
// ---------------------------------------------------------------------------------------------

/** How far a page slides when it has no origin: a short nudge (M3 forward and backward). */
private const val PageSlideFraction = 0.1f

/** Predictive back: the page shrinks to this scale at full gesture progress. */
private const val BackPreviewScale = 0.9f

/** Predictive back: how far the page drifts with the gesture, and how round its corners get. */
private val BackPreviewDrift = 16.dp
private val BackPreviewCorner = 28.dp

/** Container transform: the share of the motion over which the container covers its origin. */
private const val ContainerCoverFraction = 0.12f

/** Container transform: the share of the motion over which the container takes the page's color. */
private const val ContainerColorFraction = 0.4f

/**
 * Hosts [main] with full-screen pages opened over it.
 *
 * - The main screens stay composed underneath, so closing a page shows them instantly, with
 *   their scroll positions, pager page and blur intact. They aren't drawn while a page fully
 *   covers them.
 * - A page with an origin ([originOf], see [pageOrigin]) opens with a container transform: the
 *   element's container grows to full screen, morphing corners and color, while the page
 *   fades in; closing shrinks it back into the element. Without one, it uses forward and
 *   backward (a short slide with a fade).
 * - Predictive back: the page shrinks and drifts under the finger with the main screens
 *   visible behind it; letting go closes it, cancelling springs it back.
 * - A closing page keeps showing what it showed, even after the state behind it is cleared.
 * - Pages switching to other pages (e.g. a rule editor opening a built-in rule) fade through.
 * - While a page is open the main screens take no touches, focus or accessibility, so a
 *   keyboard can't reach their hidden controls. With a keyboard, focus moves into the page.
 *
 * Everything moves in the draw phase (graphics layers), so pages never re-layout mid-animation.
 *
 * @param page the open page, or null for the main screens.
 * @param onBack closes [page]; called when a back gesture commits.
 */
@Composable
fun <T : Any> PageHost(
    page: T?,
    originOf: (T) -> PageOrigin?,
    onBack: () -> Unit,
    main: @Composable () -> Unit,
    pageContent: @Composable (T) -> Unit
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    // The page on screen, which outlives `page` while it animates away
    var shown by remember { mutableStateOf(page) }
    var origin by remember { mutableStateOf<PageOrigin?>(null) }
    // 0 → 1: geometry (slide or container) and content opacity, on their own springs
    val geometry = remember { Animatable(if (page != null) 1f else 0f) }
    val fade = remember { Animatable(if (page != null) 1f else 0f) }
    // 0 → 1: predictive back gesture progress
    val back = remember { Animatable(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    val pageFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(page) {
        if (page != null) {
            if (shown == null) {
                origin = if (reducedMotion) null else originOf(page)
            }
            val opening = shown == null
            shown = page
            if (opening && inputModeManager.inputMode == InputMode.Keyboard) {
                // A keyboard user lands in the page; wait for it to be laid out. If it has
                // nothing to focus, let go of whatever main screen control still holds focus
                launch {
                    withFrameNanos { }
                    if (!pageFocus.requestFocus()) focusManager.clearFocus()
                }
            }
            launch { back.animateTo(0f, motion.fastPage) }
            val hasOrigin = origin != null
            launch {
                fade.animateTo(
                    1f,
                    when {
                        reducedMotion -> motion.fastEffects
                        // Let the container grow a little before the page shows inside it
                        hasOrigin -> motion.defaultEffects.delayed(60)
                        else -> motion.defaultEffects.delayed(50)
                    }
                )
            }
            // A container transform is a hero moment: the expressive spring may overshoot a hair
            geometry.animateTo(1f, if (hasOrigin) motion.defaultSpatial else motion.defaultPage)
        } else {
            val closing = shown ?: return@LaunchedEffect
            // Shrink back into the element where it is now; if it's gone, slide out instead
            if (origin != null) origin = originOf(closing)
            launch { fade.animateTo(0f, motion.fastEffects) }
            launch { back.animateTo(0f, motion.defaultPage) }
            geometry.animateTo(0f, motion.defaultPage)
            shown = null
            origin = null
        }
    }

    PredictiveBackHandler(enabled = page != null) { events ->
        try {
            events.collect { event ->
                backFromLeft = event.swipeEdge == BackEventCompat.EDGE_LEFT
                back.snapTo(event.progress)
            }
            onBack()
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f, motion.fastSpatial) }
            throw e
        }
    }

    Box(Modifier.fillMaxSize()) {
        val pageOpen = page != null
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Nothing to see under a page that fully covers the screen: skip drawing
                    val covered = shown != null && geometry.value >= 1f && fade.value >= 1f && back.value == 0f
                    alpha = if (covered) 0f else 1f
                }
                .then(
                    if (pageOpen) {
                        // Hidden from TalkBack, and from keyboard focus: focus heading in (Tab
                        // wrapping around, say) goes to the page instead, so a keyboard can't
                        // land on, and activate, a hidden control
                        Modifier
                            .clearAndSetSemantics { }
                            .focusProperties {
                                onEnter = { if (!pageFocus.requestFocus()) cancelFocusChange() }
                            }
                    } else Modifier
                )
                .focusGroup()
        ) {
            main()
        }

        val current = shown ?: return@Box
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .fillMaxSize()
                // While open, the page takes every touch; while closing, the main screens get them
                .then(
                    if (pageOpen) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope { while (true) awaitPointerEvent() }
                        }
                    } else Modifier
                )
                .graphicsLayer {
                    val full = Rect(0f, 0f, size.width, size.height)
                    val o = origin
                    val g = geometry.value
                    var rect: Rect
                    var radius: Float
                    if (o != null) {
                        val t = g.coerceIn(0f, 1f)
                        rect = lerp(o.bounds, full, t)
                        radius = lerp(o.cornerRadius.toPx(), 0f, t)
                    } else {
                        rect = full.translate((1f - g) * size.width * PageSlideFraction, 0f)
                        radius = 0f
                    }

                    val b = back.value
                    if (b > 0f) {
                        // Shrink around the screen center, drift with the finger, round off
                        val scale = lerp(1f, BackPreviewScale, b)
                        val drift = (if (backFromLeft) 1f else -1f) * BackPreviewDrift.toPx() * b
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        rect = Rect(
                            cx + (rect.left - cx) * scale + drift,
                            cy + (rect.top - cy) * scale,
                            cx + (rect.right - cx) * scale + drift,
                            cy + (rect.bottom - cy) * scale
                        )
                        radius = maxOf(radius, BackPreviewCorner.toPx() * b)
                    }

                    // Draw the page at full size, scaled to the container's width and clipped
                    // to its height: content never re-lays out
                    val s = (rect.width / size.width).coerceAtLeast(0.01f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = rect.left
                    translationY = rect.top
                    shape = ContainerShape(height = rect.height / s, radius = radius / s)
                    clip = true
                    alpha = if (o != null) 1f else fade.value
                }
                .focusRequester(pageFocus)
                .focusGroup()
                .drawBehind {
                    val o = origin ?: return@drawBehind
                    // The container takes over the element's look, then becomes the page
                    val t = geometry.value.coerceIn(0f, 1f)
                    val cover = (t / ContainerCoverFraction).coerceIn(0f, 1f)
                    // Color settles early, so a bright origin (a filled button) doesn't flash
                    // across the whole screen as it grows
                    val tint = (t / ContainerColorFraction).coerceIn(0f, 1f)
                    drawRect(lerp(o.color, background, tint).copy(alpha = cover))
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { if (origin != null) alpha = fade.value }
            ) {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = { motion.pageTransition(forward = true, reducedMotion = reducedMotion) },
                    label = "pageSwitch"
                ) { target ->
                    pageContent(target)
                }
            }
        }
    }
}

/** Rounded rect from the top of the layer, [height] tall (the container's visible part). */
private class ContainerShape(private val height: Float, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(0f, 0f, size.width, height.coerceIn(0f, size.height), CornerRadius(radius))
        )
}

/** Keys of the elements pages grow out of (see [pageOrigin]). */
object PageOriginKeys {
    const val HOME_RECENT_LINKS = "home:recent-links"
    const val SETTINGS_RECENT_LINKS = "settings:recent-links"
    const val SETTINGS_ONBOARDING = "settings:onboarding"
    const val AUTO_SANITIZE = "settings:auto-sanitize"
    const val HOME_AUTO_SANITIZE = "home:auto-sanitize"
    const val ADD_CUSTOM_RULE = "rules:add-custom"
    fun builtInRule(providerId: String) = "rules:built-in:$providerId"
    fun customRule(ruleId: String) = "rules:custom:$ruleId"
}
