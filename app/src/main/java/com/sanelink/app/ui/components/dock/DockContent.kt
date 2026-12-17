package com.sanelink.app.ui.components.dock

import android.view.accessibility.AccessibilityManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sanelink.app.R
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.SaneLinkMotionScheme
import com.sanelink.app.ui.theme.delayed
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.quickFade
import com.sanelink.app.util.trackersLabel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The leading slot: a 44dp filled circle, with room around it for the 3dp countdown ring. */
private val LeadingSlot = 52.dp
private val LeadingCircle = 44.dp
private val RingWidth = 3.dp
private val ButtonHeight = 40.dp

/**
 * Arrival order, starting as the card rises (the content rides up inside it, so the card never
 * shows empty): the circle pops, the words rise, then the buttons pop one after another.
 */
private const val LeadingDelay = 0
private const val TextDelay = 30
private const val ActionDelay = 60
private const val ActionStagger = 30

/** A message replacing another skips the circle (it stays) and comes in sooner. */
private const val SwapTextDelay = 75
private const val SwapActionDelay = 105

/** Leaving, everything goes at once, with the card. */
private const val ExitLeadingDelay = 0
private const val ExitTextDelay = 0
private const val ExitActionDelay = 0

/**
 * What the docked card shows for [message]: a round icon (with a ring counting down the time
 * left, for messages that leave by themselves), the words, and the message's buttons.
 *
 * Everything arrives in a stagger once the card has popped up: the circle pops, the words rise,
 * the buttons pop. A new message replacing this one fades through in place while the circle
 * stays and swaps its icon (with a pulse for good news), and the card's height follows on a
 * spatial spring. Leaving, the content goes first, buttons to circle.
 */
@Composable
fun DockMessageContent(
    message: DockMessage,
    onTimeout: (DockMessage) -> Unit,
    onDismiss: (DockMessage) -> Unit,
    onUndo: (DockMessage.Undoable) -> Unit,
    onClean: (DockMessage.ClipboardLink) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    // Narrow screens and large text: the text buttons become round icon buttons
    val compact = configuration.screenWidthDp < 360 || density.fontScale > 1.3f
    val firstKey = remember { message.key }

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LeadingIcon(
            message = message,
            swapped = message.key != firstKey,
            onTimeout = onTimeout,
            reducedMotion = reducedMotion,
            modifier = Modifier.dockSlot(LeadingDelay, ExitLeadingDelay, SlotMove.Pop(0.5f), reducedMotion)
        )
        Spacer(Modifier.width(12.dp))
        AnimatedContent(
            targetState = message,
            contentKey = { it.key },
            transitionSpec = {
                if (reducedMotion) {
                    motion.quickFade(clip = false)
                } else {
                    motion.fadeThrough(reducedMotion = false).let {
                        androidx.compose.animation.ContentTransform(
                            it.targetContentEnter, it.initialContentExit, it.targetContentZIndex,
                            SizeTransform(clip = false) { _, _ -> motion.defaultSpatialSpec() }
                        )
                    }
                }
            },
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.weight(1f),
            label = "dockMessage"
        ) { shown ->
            MessageBody(
                message = shown,
                swapped = shown.key != firstKey,
                compact = compact,
                onDismiss = onDismiss,
                onUndo = onUndo,
                onClean = onClean,
                reducedMotion = reducedMotion
            )
        }
    }
}

@Composable
private fun MessageBody(
    message: DockMessage,
    swapped: Boolean,
    compact: Boolean,
    onDismiss: (DockMessage) -> Unit,
    onUndo: (DockMessage.Undoable) -> Unit,
    onClean: (DockMessage.ClipboardLink) -> Unit,
    reducedMotion: Boolean
) {
    val textDelay = if (swapped) SwapTextDelay else TextDelay
    val actionDelay = if (swapped) SwapActionDelay else ActionDelay
    val (title, supporting) = when (message) {
        is DockMessage.Note -> message.text to null
        is DockMessage.Undoable -> message.text to null
        is DockMessage.ClipboardLink -> message.host to
            if (message.trackers > 0) "Copied link · ${trackersLabel(message.trackers)}" else "Copied link · can be cleaned"
    }
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val content = LocalContentColor.current

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .dockSlot(textDelay, ExitTextDelay, SlotMove.Rise, reducedMotion),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                // A site name never wraps (it would break mid-word); a sentence may take two lines
                maxLines = if (largeText && message !is DockMessage.ClipboardLink) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = content.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        when (message) {
            is DockMessage.Note -> Unit
            is DockMessage.Undoable -> {
                Spacer(Modifier.width(8.dp))
                val slot = Modifier.dockSlot(actionDelay, ExitActionDelay, SlotMove.Pop(0.6f), reducedMotion)
                if (compact) {
                    DockCircleButton(R.drawable.ic_undo, message.actionLabel, filled = true, onClick = { onUndo(message) }, reducedMotion, slot)
                } else {
                    DockPillButton(message.actionLabel, null, onClick = { onUndo(message) }, reducedMotion, slot)
                }
            }
            is DockMessage.ClipboardLink -> {
                Spacer(Modifier.width(8.dp))
                DockCircleButton(
                    R.drawable.ic_close, "Dismiss", filled = false, onClick = { onDismiss(message) }, reducedMotion,
                    Modifier.dockSlot(actionDelay, ExitActionDelay, SlotMove.Pop(0.6f), reducedMotion)
                )
                Spacer(Modifier.width(8.dp))
                val slot = Modifier.dockSlot(actionDelay + ActionStagger, ExitActionDelay, SlotMove.Pop(0.6f), reducedMotion)
                if (compact) {
                    DockCircleButton(R.drawable.ic_auto_fix_high, "Clean", filled = true, onClick = { onClean(message) }, reducedMotion, slot)
                } else {
                    // Text only, to leave the words beside it as much room as possible
                    DockPillButton("Clean", null, onClick = { onClean(message) }, reducedMotion, slot)
                }
            }
        }
    }
}

/**
 * The round icon: a filled primary circle. Messages that leave by themselves get a ring around
 * it that drains clockwise from 12 o'clock as their time runs out (the ring is a readout of real
 * time, so it runs on the clock rather than a motion spring). When a message is replaced, the
 * icon swaps in place, and good news gets a pulse.
 */
@Composable
private fun LeadingIcon(
    message: DockMessage,
    swapped: Boolean,
    onTimeout: (DockMessage) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val leaving = LocalDockLeaving.current
    val currentOnTimeout by rememberUpdatedState(onTimeout)
    val trackColor = LocalContentColor.current.copy(alpha = 0.16f)
    val ringColor = scheme.primary

    val remaining = remember { mutableFloatStateOf(1f) }
    val ringAlpha = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }

    LaunchedEffect(message.key) {
        if (swapped && message is DockMessage.Note && !reducedMotion) {
            launch { pulse.animateTo(1f, motion.fastSpatial, initialVelocity = 4f) }
        }
        val duration = message.durationMillis
        if (duration == null) {
            ringAlpha.animateTo(0f, motion.fastEffects)
            return@LaunchedEffect
        }
        // Longer when the user has asked for more time to read and act (accessibility settings)
        val flags = if (message is DockMessage.Undoable) {
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_ICONS or AccessibilityManager.FLAG_CONTENT_CONTROLS
        } else {
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_ICONS
        }
        val total = recommendedTimeout(context, duration.toInt(), flags).coerceAtLeast(1)
        remaining.floatValue = 1f
        launch { ringAlpha.animateTo(1f, if (reducedMotion) motion.fastEffects else motion.defaultEffects) }
        // The clock starts once the words are in
        delay(if (swapped) SwapTextDelay.toLong() + 150 else TextDelay.toLong() + 150)
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            if (leaving.value) return@LaunchedEffect
            val left = 1f - (now - start) / total.toFloat()
            remaining.floatValue = left.coerceIn(0f, 1f)
            if (left <= 0f) break
        }
        currentOnTimeout(message)
    }

    Box(
        modifier
            .size(LeadingSlot)
            .drawBehind {
                val a = ringAlpha.value
                if (a <= 0f) return@drawBehind
                val stroke = RingWidth.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, alpha = a, style = Stroke(stroke))
                drawArc(
                    ringColor, -90f, 360f * remaining.floatValue, false, Offset(inset, inset), arcSize,
                    alpha = a, style = Stroke(stroke, cap = StrokeCap.Round)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            modifier = Modifier
                .size(LeadingCircle)
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }
        ) {
            AnimatedContent(
                targetState = message.iconRes(),
                transitionSpec = {
                    if (reducedMotion) {
                        motion.quickFade()
                    } else {
                        (scaleIn(motion.fastSpatialSpec(), initialScale = 0.6f) + fadeIn(motion.defaultEffects.delayed(75))) togetherWith
                            (scaleOut(motion.fastPageSpec(), targetScale = 0.6f) + fadeOut(motion.fastEffects))
                    }
                },
                contentAlignment = Alignment.Center,
                label = "dockIcon"
            ) { icon ->
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@DrawableRes
private fun DockMessage.iconRes(): Int = when (this) {
    is DockMessage.Note -> icon
    is DockMessage.Undoable -> icon
    is DockMessage.ClipboardLink -> R.drawable.ic_link
}

private fun recommendedTimeout(context: android.content.Context, millis: Int, flags: Int): Int {
    val manager = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && manager != null) {
        manager.getRecommendedTimeoutMillis(millis, flags)
    } else millis
}

/** A filled pill button, 40dp tall: "Undo", or an icon and "Clean". */
@Composable
private fun DockPillButton(
    text: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        interactionSource = interaction,
        modifier = modifier.pressScale(interaction, reducedMotion)
    ) {
        Row(
            Modifier
                .heightIn(min = ButtonHeight)
                .padding(start = if (icon != null) 12.dp else 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A 40dp round button: filled (the main action when space is short) or tonal (Dismiss). */
@Composable
private fun DockCircleButton(
    @DrawableRes icon: Int,
    description: String,
    filled: Boolean,
    onClick: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val content = LocalContentColor.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (filled) scheme.primary else content.copy(alpha = 0.10f),
        contentColor = if (filled) scheme.onPrimary else content,
        interactionSource = interaction,
        modifier = modifier
            .size(ButtonHeight)
            .pressScale(interaction, reducedMotion)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = description, modifier = Modifier.size(20.dp))
        }
    }
}

/** Shrinks a little while pressed and springs back (fast spatial), as every SaneLink button does. */
@Composable
private fun Modifier.pressScale(interaction: MutableInteractionSource, reducedMotion: Boolean): Modifier {
    val motion = LocalMotionScheme.current
    val pressed by interaction.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed, reducedMotion) {
        if (!reducedMotion) scale.animateTo(if (pressed) 0.96f else 1f, motion.fastSpatial)
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** How a staggered element arrives: popping up from a smaller size, or rising into place. */
private sealed interface SlotMove {
    data class Pop(val from: Float) : SlotMove
    data object Rise : SlotMove
}

/**
 * One element of the card's stagger. Arriving it waits [enterDelay], then moves on a fast spatial
 * spring (so it overshoots) while fading in on an effects spring; leaving (the dock's
 * [LocalDockLeaving]) it waits [exitDelay] and fades out with a short drift, no bounce. Shown
 * again mid-exit, anything still mostly visible comes straight back.
 */
@Composable
private fun Modifier.dockSlot(enterDelay: Int, exitDelay: Int, move: SlotMove, reducedMotion: Boolean): Modifier {
    val motion = LocalMotionScheme.current
    val leaving = LocalDockLeaving.current
    val pos = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(leaving.value, reducedMotion) {
        if (!leaving.value) {
            val wait = if (fade.value > 0.5f) 0 else enterDelay
            if (reducedMotion) {
                pos.snapTo(1f)
                fade.animateTo(1f, motion.fastEffects)
            } else coroutineScope {
                launch { pos.animateTo(1f, motion.fastSpatial.delayed(wait)) }
                launch { fade.animateTo(1f, motion.defaultEffects.delayed(wait)) }
            }
        } else {
            exit(motion, pos, fade, exitDelay, reducedMotion)
        }
    }
    val density = LocalDensity.current
    val rise = with(density) { 12.dp.toPx() }
    val drift = with(density) { 8.dp.toPx() }
    return graphicsLayer {
        alpha = fade.value
        if (reducedMotion) return@graphicsLayer
        val p = pos.value
        when (move) {
            is SlotMove.Pop -> {
                val s = lerp(if (leaving.value) 0.85f else move.from, 1f, p)
                scaleX = s
                scaleY = s
            }
            SlotMove.Rise -> translationY = (1f - p) * (if (leaving.value) drift else rise)
        }
    }
}

private suspend fun exit(
    motion: SaneLinkMotionScheme,
    pos: Animatable<Float, AnimationVector1D>,
    fade: Animatable<Float, AnimationVector1D>,
    exitDelay: Int,
    reducedMotion: Boolean
) = coroutineScope {
    if (reducedMotion) {
        fade.animateTo(0f, motion.fastEffects)
    } else {
        launch { fade.animateTo(0f, motion.fastEffects.delayed(exitDelay)) }
        launch { pos.animateTo(0f, motion.fastPage.delayed(exitDelay)) }
    }
}
