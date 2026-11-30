package com.sanelink.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion

private val GuideOuterCorner = 28.dp
private val GuideInnerCorner = 6.dp
private val GuideSqueezeCorner = 14.dp

/**
 * One row of a segmented group on the guide's sheet, with the Rules and Recent rows' anatomy:
 * 28dp ends and 6dp seams that round off while pressed, a slight press squash, and a container
 * color drawn from [container] (read while drawing). [action] carries the row's click or toggle
 * and its semantics; [squeezeCorner] is where a lone row's corners go while pressed.
 */
@Composable
internal fun GuideRow(
    index: Int,
    count: Int,
    container: State<Color>,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    action: Modifier = Modifier,
    squeezeCorner: Dp = GuideOuterCorner,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    val motion = LocalMotionScheme.current
    val pressed by interaction.collectIsPressedAsState()
    val first = index == 0
    val last = index == count - 1
    fun cornerFor(end: Boolean): Dp = when {
        end && count == 1 -> if (pressed) squeezeCorner else GuideOuterCorner
        end -> GuideOuterCorner
        pressed -> GuideSqueezeCorner
        else -> GuideInnerCorner
    }
    val top = animateDpAsState(cornerFor(first), motion.fastSpatialSpec(), label = "guideRowTop")
    val bottom = animateDpAsState(cornerFor(last), motion.fastSpatialSpec(), label = "guideRowBottom")
    val scale = animateFloatAsState(if (pressed) 0.98f else 1f, motion.fastSpatial, label = "guideRowScale")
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
            .drawBehind { drawRect(container.value) }
            .heightIn(min = 72.dp)
            .then(action)
            .padding(contentPadding)
    )
}

/** The hero's "sane" cookie with a tick, spinning into place: the Recent rows' copied stamp. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GuideSaneStamp(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val spin = remember { Animatable(if (reducedMotion) 0f else -45f) }
    LaunchedEffect(Unit) { spin.animateTo(0f, motion.fastSpatial) }
    val shape = MaterialShapes.Cookie12Sided.toShape()
    Box(
        modifier = modifier
            .size(32.dp)
            .graphicsLayer { rotationZ = spin.value }
            .clip(shape)
            .background(scheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

