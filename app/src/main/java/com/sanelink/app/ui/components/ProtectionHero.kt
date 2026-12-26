package com.sanelink.app.ui.components

import com.sanelink.app.edition.Edition
import com.sanelink.app.edition.LogModeAccess
import com.sanelink.app.ui.theme.DisplayFont
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.collapseOut

/** What the dashboard hero shows: the real state of automatic cleaning, not just the toggle. */
enum class ProtectionStatus {
    /** Every copied link is cleaned. */
    FULL,

    /** On, but only copies made with Copy buttons are seen. */
    PARTIAL,

    /** On, but the accessibility service that does the work isn't enabled. */
    NEEDS_SETUP,

    /** On and set up, but the phone keeps SaneLink from reading copies. */
    BLOCKED,

    /** Turned off from the dashboard. */
    PAUSED
}

/** The status in a few words, the same on the dashboard and the setup page. */
internal val ProtectionStatus.headline: String
    get() = when (this) {
        ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> "Sane links on"
        ProtectionStatus.NEEDS_SETUP, ProtectionStatus.BLOCKED -> "Almost sane"
        ProtectionStatus.PAUSED -> "Insane links on"
    }

/** A [headline] as the hero and the setup page's masthead set it. */
@Composable
internal fun ProtectionHeadline(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = DisplayFont,
            fontWeight = FontWeight(900),
            lineHeight = 36.sp,
            letterSpacing = (-0.5).sp
        ),
        // Large text: a second line instead of cutting the status off
        maxLines = if (LocalDensity.current.fontScale > 1.3f) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 34.sp),
        color = color,
        modifier = modifier
    )
}

/**
 * Dashboard hero: the one bold block on the screen (M3 Expressive "hero moment").
 *
 * A shape from the expressive shape library holds the status face and morphs (with a turn)
 * whenever the status changes; the headline is set in the app's display face. Tapping the
 * card or the switch turns automatic cleaning on or off; when it can't work yet, a button
 * leads to setup.
 */
@Composable
fun ProtectionHero(
    status: ProtectionStatus,
    onToggle: (Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val isOn = status != ProtectionStatus.PAUSED
    val colors = rememberAutoMastheadColors(status)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.98f else 1f, motion.fastSpatial, label = "heroPress")
    val corner by animateDpAsState(if (isPressed) 24.dp else 36.dp, motion.fastSpatialSpec(), label = "heroCorner")

    Surface(
        onClick = { onToggle(!isOn) },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner),
        color = colors.container,
        contentColor = colors.content,
        border = if (status == ProtectionStatus.PAUSED) {
            BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f))
        } else null,
        modifier = modifier
            .fillMaxWidth()
            // Setup grows out of the hero (container transform)
            .pageOrigin(PageOriginKeys.HOME_AUTO_SANITIZE, cornerRadius = 36.dp, color = colors.container)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Column(modifier = Modifier.padding(start = 22.dp, end = 18.dp, top = 22.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AutoStatusShape(status = status, shapeColor = colors.shape, faceColor = colors.face)
                Spacer(Modifier.weight(1f))
                ExpressiveSwitch(
                    checked = isOn,
                    onCheckedChange = onToggle,
                    filledContainer = if (status != ProtectionStatus.PAUSED) colors.container to colors.content else null
                )
            }

            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = status,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "heroCopy"
            ) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProtectionHeadline(s.headline, colors.content)
                    Text(
                        text = when (s) {
                            ProtectionStatus.FULL -> "Every link you copy gets cleaned."
                            ProtectionStatus.PARTIAL -> "Links from Copy buttons get cleaned. Selected text needs one more step."
                            ProtectionStatus.NEEDS_SETUP ->
                                if (Edition.lite) "Set up Shizuku or device logs so links you copy get cleaned."
                                // Below Android 10 only the service is needed, and it catches every copy
                                else if (LogModeAccess.needsSignal) "Start Shizuku, or turn on accessibility or device logs, so links you copy get cleaned."
                                else "Turn on the accessibility service so links you copy get cleaned."
                            ProtectionStatus.BLOCKED -> "Your phone keeps SaneLink from reading what you copy."
                            ProtectionStatus.PAUSED -> "Good luck with your insane links ig"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.content.copy(alpha = 0.82f)
                    )
                }
            }

            val setupVisible = status != ProtectionStatus.FULL && status != ProtectionStatus.PAUSED
            // Keeps its label while collapsing
            val setupStatus = rememberExitingValue(status.takeIf { setupVisible })
            AnimatedVisibility(
                visible = setupVisible,
                enter = motion.expandIn(reducedMotion),
                exit = motion.collapseOut(reducedMotion)
            ) {
                Button(
                    onClick = onOpenSetup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.content,
                        contentColor = colors.container
                    ),
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Text(
                        text = when (setupStatus) {
                            ProtectionStatus.PARTIAL -> "Catch every copy"
                            ProtectionStatus.BLOCKED -> "Fix it"
                            else -> "Set up"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
