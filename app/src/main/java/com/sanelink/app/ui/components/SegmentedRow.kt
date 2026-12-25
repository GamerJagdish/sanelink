package com.sanelink.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanelink.app.ui.theme.LocalMotionScheme

internal val RowOuterCorner = 28.dp
internal val RowInnerCorner = 6.dp
internal val RowSqueezeCorner = 14.dp

/**
 * One row of a segmented group: 28dp ends, 6dp seams that round off a little while pressed, and a
 * slight press squash over [color], all read while drawing. [action] carries the row's click or
 * toggle and its semantics; [loneSqueezeCorner] is where a lone row's corners go while pressed.
 */
@Composable
internal fun SegmentedRow(
    index: Int,
    count: Int,
    color: () -> Color,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    action: Modifier = Modifier,
    loneSqueezeCorner: Dp = RowOuterCorner,
    content: @Composable RowScope.() -> Unit
) {
    val motion = LocalMotionScheme.current
    val pressed by interaction.collectIsPressedAsState()
    fun cornerFor(end: Boolean): Dp = when {
        end && count == 1 && pressed -> loneSqueezeCorner
        end -> RowOuterCorner
        pressed -> RowSqueezeCorner
        else -> RowInnerCorner
    }
    val top = animateDpAsState(cornerFor(index == 0), motion.fastSpatialSpec(), label = "rowTop")
    val bottom = animateDpAsState(cornerFor(index == count - 1), motion.fastSpatialSpec(), label = "rowBottom")
    val scale = animateFloatAsState(if (pressed) 0.98f else 1f, motion.fastSpatial, label = "rowScale")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = RoundedCornerShape(top.value, top.value, bottom.value, bottom.value)
                clip = true
            }
            .drawBehind { drawRect(color()) }
            .heightIn(min = 72.dp)
            .then(action)
    )
}
