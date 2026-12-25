package com.sanelink.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHapticIfEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether a copy button says "Copied" right now. */
@Stable
internal class CopiedFlash {
    internal var shownAt by mutableLongStateOf(0L)
    val on: Boolean get() = shownAt > 0L

    fun show() {
        shownAt = System.currentTimeMillis()
    }
}

/** A [CopiedFlash] that goes out by itself after a moment; showing it again starts the moment over. */
@Composable
internal fun rememberCopiedFlash(): CopiedFlash {
    val flash = remember { CopiedFlash() }
    LaunchedEffect(flash.shownAt) {
        if (flash.on) {
            delay(1600)
            flash.shownAt = 0L
        }
    }
    return flash
}

/**
 * Copy (wide, filled primary) and Share (square): a button pair of different widths, used
 * wherever a clean link is offered. Copy confirms itself ("Copied", with a tick) for a moment.
 * [trailing] adds more squares after Share (the Recent links page adds Delete).
 */
@Composable
internal fun CleanLinkActions(
    copyLabel: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    shareContainer: Color,
    shareContent: Color,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flash = rememberCopiedFlash()
    val copied = flash.on

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        PressableSurface(
            onClick = {
                onCopy()
                flash.show()
                scope.launch { context.performClickHapticIfEnabled() }
            },
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            restingCorner = 28,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AnimatedContent(copied, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "copyIcon") { done ->
                    Icon(
                        painter = painterResource(if (done) R.drawable.ic_check else R.drawable.ic_content_copy),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                AnimatedContent(copied, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "copyLabel") { done ->
                    Text(
                        text = if (done) "Copied" else copyLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 15.sp)
                    )
                }
            }
        }
        SquareAction(
            iconRes = R.drawable.ic_share,
            description = "Share clean link",
            container = shareContainer,
            content = shareContent,
            onClick = onShare
        )
        trailing?.invoke(this)
    }
}

/** A 56dp square icon action, the same press feel as the Copy button. */
@Composable
internal fun SquareAction(
    iconRes: Int,
    description: String,
    container: Color,
    content: Color,
    onClick: () -> Unit
) {
    PressableSurface(
        onClick = onClick,
        color = container,
        contentColor = content,
        restingCorner = 18,
        modifier = Modifier.size(56.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = description,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** A button surface that squishes and squares off a little while pressed. */
@Composable
internal fun PressableSurface(
    onClick: () -> Unit,
    color: Color,
    contentColor: Color,
    restingCorner: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "pressScale")
    val corner by animateDpAsState(if (pressed) 16.dp else restingCorner.dp, motion.fastSpatialSpec(), label = "pressCorner")
    Surface(
        onClick = onClick,
        color = color,
        contentColor = contentColor,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
        modifier = modifier
            .semantics { role = Role.Button }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        content()
    }
}
