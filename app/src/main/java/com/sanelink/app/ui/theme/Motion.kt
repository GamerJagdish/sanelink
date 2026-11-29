package com.sanelink.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * SaneLink motion tokens: the Material 3 Expressive motion physics system.
 *
 * Values are the published M3 spring tokens (`md.sys.motion.spring.*`):
 * - **Spatial** springs move things (position, size, scale, corners) and may overshoot.
 *   Expressive scheme: fast 0.6 / 800, default 0.8 / 380, slow 0.8 / 200.
 * - **Effects** springs change color and opacity and never overshoot.
 *   fast 1.0 / 3800, default 1.0 / 1600, slow 1.0 / 800.
 * - **Page** springs are the standard scheme's spatial springs (0.9 damping). M3 keeps
 *   transitions between screens free of bounce ("common transitions should not use overt style
 *   effects like bouncy springs"); the expressive bounce is for components and hero moments.
 *
 * Speed follows size: fast for small components (buttons, switches), default for things that
 * partly cover the screen, slow for full-screen or hero motion.
 */
@Immutable
data class SaneLinkMotionScheme(
    // Spatial (expressive): components, cards, shape morphs
    val fastSpatial: SpringSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 800f),
    val defaultSpatial: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 380f),
    val slowSpatial: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 200f),

    // Effects: alpha and color, critically damped
    val fastEffects: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 3800f),
    val defaultEffects: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 1600f),
    val slowEffects: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 800f),
    val fastColorEffects: SpringSpec<Color> = spring(dampingRatio = 1f, stiffness = 3800f),
    val defaultColorEffects: SpringSpec<Color> = spring(dampingRatio = 1f, stiffness = 1600f),

    // Page (standard spatial): screen transitions, pager settling, list reordering
    val fastPage: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 1400f),
    val defaultPage: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 700f),
) {
    // The tokens above are typed for Float. These give the same springs for any type
    // (Dp, IntOffset, IntSize, ...), e.g. animateDpAsState(animationSpec = fastSpatialSpec()).
    fun <T> fastSpatialSpec(): SpringSpec<T> = fastSpatial.retyped()
    fun <T> defaultSpatialSpec(): SpringSpec<T> = defaultSpatial.retyped()
    fun <T> slowSpatialSpec(): SpringSpec<T> = slowSpatial.retyped()
    fun <T> fastEffectsSpec(): SpringSpec<T> = fastEffects.retyped()
    fun <T> defaultEffectsSpec(): SpringSpec<T> = defaultEffects.retyped()
    fun <T> fastPageSpec(): SpringSpec<T> = fastPage.retyped()
    fun <T> defaultPageSpec(): SpringSpec<T> = defaultPage.retyped()

    private fun <T> SpringSpec<Float>.retyped(): SpringSpec<T> =
        spring(dampingRatio, stiffness, visibilityThreshold = null)
}

/**
 * CompositionLocal providing the current [SaneLinkMotionScheme].
 */
val LocalMotionScheme = staticCompositionLocalOf { SaneLinkMotionScheme() }

/**
 * Detects whether the user or system has enabled "Remove animations" / "Reduced Motion"
 * in Android Accessibility settings, as mandated by Material 3 Motion guidelines.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val animScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            val transScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1f
            )
            animScale == 0f || transScale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Transition patterns (m3.material.io/styles/motion/transitions)
// ---------------------------------------------------------------------------------------------

/**
 * How long the incoming side of a fade-through waits, so the outgoing content is (almost)
 * gone first. M3: "Fully fade out content before fading new content in."
 */
private const val FadeThroughDelayMillis = 75

/** Forward/backward slide distance: a short nudge, not the full width (M3 Android default). */
private const val PageSlideFraction = 0.1f

/**
 * Forward and backward: moving one level deeper or back out (a page opening from a row or a
 * button). Screens slide a short way along X while fading through each other.
 */
fun SaneLinkMotionScheme.pageTransition(forward: Boolean, reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return quickFade()
    val sign = if (forward) 1 else -1
    val enter = slideInHorizontally(defaultPageSpec<IntOffset>()) { (sign * it * PageSlideFraction).toInt() } +
        fadeIn(defaultEffects.delayed(FadeThroughDelayMillis))
    val exit = slideOutHorizontally(defaultPageSpec<IntOffset>()) { (-sign * it * PageSlideFraction).toInt() } +
        fadeOut(fastEffects)
    return (enter togetherWith exit).sized(SizeTransform(clip = false))
}

/**
 * Fade through: content in one place is replaced by unrelated content (a title, a card's
 * body, a mode switch). The new content grows in slightly as the old fades away first.
 */
fun SaneLinkMotionScheme.fadeThrough(reducedMotion: Boolean, clip: Boolean = false): ContentTransform {
    if (reducedMotion) return quickFade(clip)
    return (
        (fadeIn(defaultEffects.delayed(FadeThroughDelayMillis)) + scaleIn(defaultSpatial, initialScale = 0.92f))
            togetherWith fadeOut(fastEffects)
        ).sized(SizeTransform(clip = clip) { _, _ -> defaultPageSpec() })
}

/** Title swap in a top app bar: a fade through with a short vertical nudge. */
fun SaneLinkMotionScheme.titleSwapTransition(reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return quickFade()
    return (
        (slideInVertically(fastSpatialSpec<IntOffset>()) { -it / 3 } + fadeIn(defaultEffects.delayed(FadeThroughDelayMillis)))
            togetherWith (slideOutVertically(fastPageSpec<IntOffset>()) { it / 3 } + fadeOut(fastEffects))
        ).sized(SizeTransform(clip = false))
}

/**
 * Value change in place (counters, labels): the new value slides in from the direction the
 * value moved.
 */
fun SaneLinkMotionScheme.rollTransition(up: Boolean, reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return quickFade()
    val sign = if (up) 1 else -1
    return (
        (slideInVertically(fastSpatialSpec<IntOffset>()) { sign * it } + fadeIn(fastEffects))
            togetherWith (slideOutVertically(fastPageSpec<IntOffset>()) { -sign * it } + fadeOut(fastEffects))
        ).sized(SizeTransform(clip = false))
}

/**
 * Enter within the screen: a component expands along Y away from where it is anchored,
 * content fading in once there is room for it.
 */
fun SaneLinkMotionScheme.expandIn(reducedMotion: Boolean, from: Alignment.Vertical = Alignment.Top): EnterTransition =
    if (reducedMotion) {
        fadeIn(fastEffects)
    } else {
        expandVertically(defaultSpatialSpec<IntSize>(), expandFrom = from) +
            fadeIn(defaultEffects.delayed(FadeThroughDelayMillis))
    }

/** Exit within the screen: quicker than the enter (exits need less attention), no bounce. */
fun SaneLinkMotionScheme.collapseOut(reducedMotion: Boolean, towards: Alignment.Vertical = Alignment.Top): ExitTransition =
    if (reducedMotion) {
        fadeOut(fastEffects)
    } else {
        shrinkVertically(fastPageSpec<IntSize>(), shrinkTowards = towards) + fadeOut(fastEffects)
    }

/**
 * Lateral: peers at the same level slide in unison, without a fade, which hints that they
 * can be swiped. [direction] is 1 when moving forward (content enters from the right).
 */
fun SaneLinkMotionScheme.tabSwitchTransition(direction: Int, reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return quickFade()
    return (
        slideInHorizontally(defaultPageSpec<IntOffset>()) { direction * it }
            togetherWith slideOutHorizontally(defaultPageSpec<IntOffset>()) { -direction * it }
        ).sized(SizeTransform(clip = false))
}

/** Reduced motion: a quick fade instead of movement, as M3 asks for. */
fun SaneLinkMotionScheme.quickFade(clip: Boolean = false): ContentTransform =
    (fadeIn(fastEffects) togetherWith fadeOut(fastEffects)).sized(SizeTransform(clip = clip))

// ---------------------------------------------------------------------------------------------
// Delayed springs
// ---------------------------------------------------------------------------------------------

/**
 * This spec, held at its start value for [delayMillis] first. Springs have no delay of their
 * own; fade-throughs need the incoming fade to wait for the outgoing one.
 */
fun <T> FiniteAnimationSpec<T>.delayed(delayMillis: Int): FiniteAnimationSpec<T> =
    if (delayMillis <= 0) this else DelayedSpec(delayMillis * 1_000_000L, this)

private class DelayedSpec<T>(
    private val delayNanos: Long,
    private val spec: FiniteAnimationSpec<T>
) : FiniteAnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<T, V>): VectorizedFiniteAnimationSpec<V> =
        DelayedVectorizedSpec(delayNanos, spec.vectorize(converter))

    override fun equals(other: Any?): Boolean =
        other is DelayedSpec<*> && other.delayNanos == delayNanos && other.spec == spec

    override fun hashCode(): Int = 31 * delayNanos.hashCode() + spec.hashCode()
}

private class DelayedVectorizedSpec<V : AnimationVector>(
    private val delayNanos: Long,
    private val spec: VectorizedFiniteAnimationSpec<V>
) : VectorizedFiniteAnimationSpec<V> {
    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        if (playTimeNanos < delayNanos) initialValue
        else spec.getValueFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        if (playTimeNanos < delayNanos) initialVelocity
        else spec.getVelocityFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)

    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        delayNanos + spec.getDurationNanos(initialValue, targetValue, initialVelocity)
}

/** [ContentTransform] with its size animation replaced (the `using` infix only exists inside transition scopes). */
private fun ContentTransform.sized(sizeTransform: SizeTransform?): ContentTransform =
    ContentTransform(targetContentEnter, initialContentExit, targetContentZIndex, sizeTransform)
