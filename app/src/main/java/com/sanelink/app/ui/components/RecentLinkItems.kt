package com.sanelink.app.ui.components

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.googleSansFlex
import com.sanelink.app.ui.theme.DisplayNumberFont
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.TextAutoSize
import android.content.Context
import android.os.Build
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme

/**
 * Copies a link from the recent log as SaneLink's own clipboard write, so background
 * auto-clean leaves it alone. This is how the original (uncleaned) link can be recovered.
 *
 * Android 13+ already confirms every copy with its own overlay, so the toast is only
 * shown on older versions.
 */
fun copyFromRecent(context: Context, text: String, isOriginal: Boolean) {
    ClipboardCleaner.writeOwnClip(context, text)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val msg = if (isOriginal) "Original link copied" else "Clean link copied"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
}

private val URL_HOST = Regex("""https?://(?:www\.)?([^/\s?#:]+)""", RegexOption.IGNORE_CASE)

/** "youtube.com" for a link, used as the item's title. */
fun recentLinkDomain(link: RecentLink): String =
    (URL_HOST.find(link.clean) ?: URL_HOST.find(link.original))
        ?.groupValues?.get(1)?.lowercase()
        ?: "Link"

/** "Just now", "5 min. ago", "Yesterday"… */
fun relativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String =
    if (now - timestamp < DateUtils.MINUTE_IN_MILLIS) {
        "Just now"
    } else {
        DateUtils.getRelativeTimeSpanString(
            timestamp, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }

/**
 * Monogram shapes, each with the turn that lands it on the same pose (its symmetry). None of the
 * hero's status shapes or the totals' tracker/link shapes. Arch has no symmetry turn: it pops.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val MonogramShapes = listOf(
    MaterialShapes.Cookie4Sided to 90f,
    MaterialShapes.Cookie6Sided to 60f,
    MaterialShapes.Cookie7Sided to 360f / 7,
    MaterialShapes.Clover8Leaf to 45f,
    MaterialShapes.Pentagon to 72f,
    MaterialShapes.Gem to 180f,
    MaterialShapes.PuffyDiamond to 90f,
    MaterialShapes.Arch to 0f
)

internal val MonogramFont = googleSansFlex(weight = 900, width = 110f, roundness = 100f, opticalSize = 24f)

/** How far [domain]'s monogram shape turns to land on the same pose; 0 when it can only pop. */
internal fun monogramNotch(domain: String): Float =
    MonogramShapes[Math.floorMod(domain.hashCode(), MonogramShapes.size)].second

/** [domain]'s monogram shape, as [DomainMonogram] draws it (for badges that morph into it). */
internal fun monogramPolygon(domain: String): RoundedPolygon =
    MonogramShapes[Math.floorMod(domain.hashCode(), MonogramShapes.size)].first

/** [domain]'s monogram tone: its container color and the color on it, as [DomainMonogram] paints it. */
@Composable
internal fun monogramTone(domain: String): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    // Shape and tone come from independent bits of the hash: 24 looks
    return when (Math.floorMod(Math.floorDiv(domain.hashCode(), MonogramShapes.size), 3)) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
}

/**
 * Letter avatar for a site, in a library shape and a tone (primary, secondary or tertiary
 * container) both picked from the domain: the same site always looks the same, on the
 * dashboard, on the Recent links page and on its rule, and a list never turns monotone. [turn]
 * and [pop] move the shape only; the letter stays upright. [muted] (0 to 1) fades the tone to
 * grey for something switched off. All three are read while drawing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DomainMonogram(
    domain: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    turn: () -> Float = { 0f },
    pop: () -> Float = { 1f },
    muted: () -> Float = { 0f }
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = monogramTone(domain)
    val shape = monogramPolygon(domain).toShape()
    val mutedContainer = scheme.surfaceContainerHighest
    val mutedContent = scheme.onSurfaceVariant
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    rotationZ = turn()
                    scaleX = pop()
                    scaleY = pop()
                    this.shape = shape
                    clip = true
                }
                .drawBehind { drawRect(lerp(container, mutedContainer, muted())) }
        )
        BasicText(
            text = domain.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
            style = TextStyle(fontFamily = MonogramFont, fontWeight = FontWeight(900), fontSize = (size.value * 0.42f).sp),
            color = { lerp(content, mutedContent, muted()) }
        )
    }
}
