package com.sanelink.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion

/**
 * A filter pill: an optional site monogram, a label and an optional count. Picked, it fills with
 * the secondary color and squares off, and its monogram turns a notch (back again when let go).
 * Used for the Recent links site filter and the Rules tab's quick filters.
 */
@Composable
fun FilterPill(
    label: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    spoken: String,
    modifier: Modifier = Modifier,
    monogram: String? = null,
    // Sharing a row equally with its siblings: the label centres and the side padding tightens
    equalWidth: Boolean = false,
    // On a surface of the default color (a raised sheet), pass a lifted tone so the pill shows
    unselectedContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) scheme.secondary else unselectedContainer, motion.defaultColorEffects, label = "pillContainer"
    )
    val content by animateColorAsState(
        if (selected) scheme.onSecondary else scheme.onSurface, motion.defaultColorEffects, label = "pillContent"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when {
            pressed -> 10.dp
            selected -> 14.dp
            else -> 22.dp
        },
        motion.fastSpatialSpec(),
        label = "pillCorner"
    )
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "pillScale")
    val turn = remember { Animatable(0f) }
    var firstSelected by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (firstSelected) {
            firstSelected = false
            return@LaunchedEffect
        }
        if (monogram == null || reducedMotion) return@LaunchedEffect
        val notch = monogramNotch(monogram)
        if (notch != 0f) turn.animateTo(turn.targetValue + if (selected) notch else -notch, motion.defaultSpatial)
    }
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content,
        interactionSource = interaction,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = spoken }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (equalWidth) Arrangement.Center else Arrangement.Start,
            modifier = Modifier
                .padding(
                    start = if (equalWidth) 8.dp else if (monogram != null) 6.dp else 18.dp,
                    end = if (equalWidth) 8.dp else if (count != null) 16.dp else 18.dp
                )
                .clearAndSetSemantics { }
        ) {
            if (monogram != null) {
                DomainMonogram(domain = monogram, size = 32.dp, turn = { turn.value })
                Spacer(Modifier.width(8.dp))
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            if (count != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "%,d".format(count),
                    style = TextStyle(fontFamily = DisplayNumberFont, fontWeight = FontWeight(900), fontSize = 15.sp),
                    color = if (selected) content else content.copy(alpha = 0.72f),
                    maxLines = 1
                )
            }
        }
    }
}
