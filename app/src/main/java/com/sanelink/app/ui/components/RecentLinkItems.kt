package com.sanelink.app.ui.components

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
private val URL_SCHEME = Regex("""^https?://(www\.)?""", RegexOption.IGNORE_CASE)

/** "youtube.com" for a link, used as the item's title. */
fun recentLinkDomain(link: RecentLink): String =
    (URL_HOST.find(link.clean) ?: URL_HOST.find(link.original))
        ?.groupValues?.get(1)?.lowercase()
        ?: "Link"

private fun removedLabel(link: RecentLink): String = when (link.removed.size) {
    0 -> "Cleaned"
    1 -> "1 tracker"
    else -> "${link.removed.size} trackers"
}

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

private val MonogramFont = googleSansFlex(weight = 900, width = 110f, roundness = 100f, opticalSize = 24f)

/** How far [domain]'s monogram shape turns to land on the same pose; 0 when it can only pop. */
internal fun monogramNotch(domain: String): Float =
    MonogramShapes[Math.floorMod(domain.hashCode(), MonogramShapes.size)].second

/**
 * Letter avatar for a site, in a library shape and a tone (primary, secondary or tertiary
 * container) both picked from the domain: the same site always looks the same, on the
 * dashboard and on the Recent links page, and a list never turns monotone. [turn] and [pop]
 * move the shape only (read while drawing); the letter stays upright.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DomainMonogram(
    domain: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    turn: () -> Float = { 0f },
    pop: () -> Float = { 1f }
) {
    val scheme = MaterialTheme.colorScheme
    val hash = domain.hashCode()
    // Shape and tone come from independent bits of the hash: 24 looks
    val polygon = MonogramShapes[Math.floorMod(hash, MonogramShapes.size)].first
    val (container, content) = when (Math.floorMod(Math.floorDiv(hash, MonogramShapes.size), 3)) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    rotationZ = turn()
                    scaleX = pop()
                    scaleY = pop()
                }
                .clip(polygon.toShape())
                .background(container)
        )
        Text(
            text = domain.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
            style = TextStyle(fontFamily = MonogramFont, fontWeight = FontWeight(900), fontSize = (size.value * 0.42f).sp),
            color = content
        )
    }
}

/**
 * Dashboard row, set like a payment: the site's monogram, the site and where and when it was
 * cleaned, and the trackers removed as a tracker-colored amount ("−2"). Tapping copies the
 * clean link; the amount turns into a check for a moment.
 */
@Composable
fun RecentLinkPreviewItem(link: RecentLink, index: Int, count: Int, copied: Boolean, onCopyClean: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val domain = remember(link.id) { recentLinkDomain(link) }
    val removed = link.removed.size
    val time = relativeTime(link.timestamp)
    // Narrow screens: just the time, so the site keeps its room
    val showSource = LocalConfiguration.current.screenWidthDp >= 360
    ExpressiveSegmentedListItem(
        index = index,
        count = count,
        onClick = onCopyClean,
        containerColor = scheme.surfaceBright,
        border = null,
        outerRadius = 28.dp,
        innerRadius = 6.dp,
        // One spoken summary for the row. The clearing drops the Surface's own click action,
        // so the action (with what it does) is set again here.
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = buildString {
                append(domain).append(", ")
                append(if (removed == 0) "cleaned" else if (removed == 1) "1 tracker removed" else "$removed trackers removed")
                append(", ").append(time)
            }
            role = Role.Button
            onClick(label = "Copy clean link") {
                onCopyClean()
                true
            }
        },
        leading = { DomainMonogram(domain, size = 48.dp) },
        headline = {
            Text(
                text = domain,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Text(
                text = if (showSource) "${link.source.label} · $time" else time,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            Box(modifier = Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.CenterEnd) {
                AnimatedContent(
                    targetState = copied,
                    transitionSpec = { motion.fadeThrough(reducedMotion) },
                    label = "recentAmount"
                ) { isCopied ->
                    when {
                        isCopied -> Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        removed > 0 -> Text(
                            text = "\u2212$removed",
                            style = TextStyle(
                                fontFamily = DisplayNumberFont,
                                fontWeight = FontWeight(900),
                                fontSize = 24.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = scheme.tertiary,
                            maxLines = 1
                        )
                        else -> Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = scheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    )
}

/**
 * Three-line list item for the Recent links page: site, clean link, and how and when it was
 * cleaned. Tapping it expands in place to show the original link, what was removed and the
 * actions. While open, its corners round out and it moves to a brighter container, so it
 * reads as one open item within the list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecentLinkListItem(
    link: RecentLink,
    index: Int,
    count: Int,
    expanded: Boolean,
    timeLabel: String,
    onToggle: () -> Unit,
    onCopyClean: () -> Unit,
    onCopyOriginal: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val domain = remember(link.id) { recentLinkDomain(link) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val innerRadius by animateDpAsState(
        targetValue = when {
            expanded -> 24.dp
            isPressed -> 10.dp
            else -> 4.dp
        },
        animationSpec = motion.fastSpatialSpec(),
        label = "recentItemCorner"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = motion.fastSpatial,
        label = "recentItemScale"
    )
    val container by animateColorAsState(
        targetValue = if (expanded) scheme.surfaceContainerHigh else scheme.surfaceContainer,
        animationSpec = motion.defaultColorEffects,
        label = "recentItemColor"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        animationSpec = motion.fastSpatial,
        label = "recentItemChevron"
    )

    Surface(
        onClick = onToggle,
        shape = expressiveSegmentShape(index, count, innerRadius),
        color = container,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DomainMonogram(domain)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = link.clean.replaceFirst(URL_SCHEME, ""),
                        fontFamily = GoogleSansCode,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface.copy(alpha = 0.85f),
                        maxLines = if (expanded) 4 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Narrow screens skip where it came from, so the time still fits
                    val showSource = LocalConfiguration.current.screenWidthDp >= 360
                    Text(
                        text = listOfNotNull(link.source.label.takeIf { showSource }, removedLabel(link), timeLabel)
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = motion.expandIn(rememberReducedMotion()),
                exit = motion.collapseOut(rememberReducedMotion())
            ) {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DetailBlock(label = "Original") {
                        Text(
                            text = link.original,
                            fontFamily = GoogleSansCode,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (link.removed.isNotEmpty()) {
                        DetailBlock(label = "Removed") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val shown = link.removed.take(MAX_TAGS)
                                shown.forEach { param ->
                                    RuleTag(text = param, containerColor = scheme.errorContainer, contentColor = scheme.onErrorContainer)
                                }
                                if (link.removed.size > shown.size) {
                                    RuleTag(
                                        text = "+${link.removed.size - shown.size}",
                                        containerColor = scheme.surfaceContainerHighest,
                                        contentColor = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    BoxWithConstraints {
                    // Narrow screens: a copy icon carries the "Copy" and the labels shorten
                    val compact = maxWidth < 300.dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CopyButton(
                            label = if (compact) "Clean" else "Copy clean",
                            showIcon = compact,
                            filled = true,
                            onClick = onCopyClean,
                            modifier = Modifier.weight(1f)
                        )
                        CopyButton(
                            label = if (compact) "Original" else "Copy original",
                            showIcon = compact,
                            filled = false,
                            onClick = onCopyOriginal,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveTactileIconButton(onClick = onDelete) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Delete from recent links",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyButton(label: String, showIcon: Boolean, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExpressiveTactileButton(
        onClick = onClick,
        filled = filled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        if (showIcon) {
            Icon(
                painter = painterResource(R.drawable.ic_content_copy),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun DetailBlock(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        content()
    }
}

private const val MAX_TAGS = 8
