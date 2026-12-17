package com.sanelink.app.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.history.cleanPath
import com.sanelink.app.core.history.linkHost
import com.sanelink.app.core.history.redirectChipLabel
import com.sanelink.app.core.history.trackerRanges
import com.sanelink.app.core.history.unplacedTrackers
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.max
import kotlin.math.min

/** Where a recent row lives: the dashboard's peek (no Delete, shorter details) or the full page. */
enum class RecentRowVariant { Dashboard, Page }

/** What a recent row shows, worked out once per link. */
@Immutable
data class RecentRowModel(
    val link: RecentLink,
    val domain: String,
    // The domain with break opportunities after its dots, so it only ever wraps between labels
    val domainWrapped: String,
    // "/reel/DgSXe1yNPHt/": tells apart several links to the same site
    val path: String?
)

fun RecentLink.toRowModel(): RecentRowModel {
    val domain = recentLinkDomain(this)
    return RecentRowModel(
        link = this,
        domain = domain,
        domainWrapped = domain.replace(".", ".​"),
        path = cleanPath(clean)
    )
}

/** How a link was cleaned, said as a sentence for the open row. */
private fun provenance(source: CleanSource): String = when (source) {
    CleanSource.AUTO -> "Cleaned when you copied it"
    CleanSource.TILE -> "Cleaned from Quick Settings"
    CleanSource.SHARE -> "Cleaned from the share sheet"
    CleanSource.TEXT_SELECTION -> "Cleaned from text selection"
    CleanSource.OPENED -> "Cleaned when you opened it"
    CleanSource.IN_APP -> "Cleaned in SaneLink"
}

private fun trackersPhrase(n: Int) = when (n) {
    0 -> "cleaned"
    1 -> "1 tracker removed"
    else -> "$n trackers removed"
}

/** Collapsed corner radius between rows of a group, and the outer radius of a group. */
private val InnerCorner = 6.dp
private val OuterCorner = 28.dp

/**
 * A cleaned link, the same in the dashboard's Recent sheet and on the Recent links page.
 *
 * Closed, it's a payment-style row: the site's shaped monogram, the site and the link's path,
 * and the trackers removed as a tracker-colored amount over the time. Tap opens it in place:
 * it lifts out of its group (neighbors round off toward it), the monogram turns a notch, and
 * the link appears before and after cleaning, trackers struck through where they sat, with
 * Copy and Share (and Delete on the page). Holding a closed row copies its clean link: it tints
 * while held, and a "sane" stamp lands in the amount's place when it copies.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecentLinkRow(
    row: RecentRowModel,
    index: Int,
    count: Int,
    variant: RecentRowVariant,
    expanded: Boolean,
    copied: Boolean,
    aboveExpanded: Boolean,
    belowExpanded: Boolean,
    timeLabel: String,
    compact: Boolean,
    onToggle: () -> Unit,
    onHoldCopy: () -> Unit,
    onCopyClean: () -> Unit,
    onCopyOriginal: () -> Unit,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** The faded gap at the top of the list it's in, which an opened row stays clear of. */
    topGap: Dp = 0.dp
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val link = row.link
    // Trackers only: an unwrapped redirect isn't counted (it shows in the details), so the
    // amount matches the day headers and the page's totals
    val removed = link.removed.count { !it.startsWith("redirect:") }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // A hold shows itself once it outlasts a tap
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, expanded) {
        holding = false
        if (pressed && !expanded) {
            delay(120)
            holding = true
        }
    }
    val squeezed = (pressed || holding) && !expanded

    // Read only while laying out or drawing (no per-frame recomposition)
    val topCorner = animateDpAsState(
        when {
            count == 1 || index == 0 || expanded -> OuterCorner
            aboveExpanded -> 20.dp
            squeezed -> 14.dp
            else -> InnerCorner
        },
        motion.fastSpatialSpec(),
        label = "rowTop"
    )
    val bottomCorner = animateDpAsState(
        when {
            count == 1 || index == count - 1 || expanded -> OuterCorner
            belowExpanded -> 20.dp
            squeezed -> 14.dp
            else -> InnerCorner
        },
        motion.fastSpatialSpec(),
        label = "rowBottom"
    )
    val lift = animateDpAsState(if (expanded) 6.dp else 0.dp, motion.defaultSpatialSpec(), label = "rowLift")
    val scale = animateFloatAsState(if (pressed && !expanded) 0.98f else 1f, motion.fastSpatial, label = "rowScale")
    val container = animateColorAsState(
        when {
            copied && !expanded -> lerp(scheme.surfaceBright, scheme.primaryContainer, 0.6f)
            holding && !expanded -> lerp(scheme.surfaceBright, scheme.primaryContainer, 0.35f)
            else -> scheme.surfaceBright
        },
        motion.defaultColorEffects,
        label = "rowContainer"
    )

    // The monogram turns a notch on open and back on close (pops when its shape has no notch)
    val turn = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    var turnTarget by remember { mutableFloatStateOf(0f) }
    var firstExpandedValue by remember { mutableStateOf(true) }
    LaunchedEffect(expanded) {
        if (firstExpandedValue) {
            firstExpandedValue = false
            return@LaunchedEffect
        }
        if (reducedMotion) return@LaunchedEffect
        val notch = monogramNotch(row.domain)
        if (notch == 0f) {
            pop.animateTo(if (expanded) 1.08f else 0.94f, motion.fastSpatial)
            pop.animateTo(1f, motion.fastSpatial)
        } else {
            turnTarget += if (expanded) notch else -notch
            turn.animateTo(turnTarget, motion.defaultSpatial)
        }
    }

    // Opening keeps the whole row in view, clear of the docked bar and the fade at the top
    val bringIntoView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val bottomBarPx = with(density) { LocalBottomBarHeight.current.toPx() }
    val body = remember { MutableTransitionState(expanded) }
    body.targetState = expanded
    LaunchedEffect(expanded) {
        // Only after an actual open: a row composed already open (scrolled back) stays put
        if (!expanded || body.currentState) return@LaunchedEffect
        snapshotFlow { body.isIdle && body.currentState }.first { it }
        bringIntoView.bringIntoView(Rect(0f, -with(density) { topGap.toPx() }, size.width.toFloat(), size.height + bottomBarPx))
    }

    val context = LocalContext.current
    val summary = buildString {
        append(row.domain)
        row.path?.trimStart('/')?.takeIf { it.isNotEmpty() }?.let { append(", ").append(it) }
        append(", ").append(trackersPhrase(removed))
        append(", ").append(link.source.label.lowercase())
        append(", ").append(timeLabel)
        if (copied) append(", clean link copied")
    }

    Column(
        modifier = modifier
            .layout { measurable, constraints ->
                val gap = lift.value.roundToPx()
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height + 2 * gap) { placeable.place(0, gap) }
            }
            .onSizeChanged { size = it }
            .bringIntoViewRequester(bringIntoView)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = RoundedCornerShape(topCorner.value, topCorner.value, bottomCorner.value, bottomCorner.value)
                clip = true
            }
            .drawBehind { drawRect(container.value) }
    ) {
        // Header: the clickable node keeps its own actions; only its children are silenced
        Box(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    hapticFeedbackEnabled = false,
                    onClickLabel = if (expanded) "Hide details" else "Show details",
                    onLongClickLabel = if (expanded) null else "Copy clean link",
                    onLongClick = if (expanded) null else onHoldCopy,
                    onClick = onToggle
                )
                .semantics {
                    contentDescription = summary
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                    if (copied) liveRegion = LiveRegionMode.Polite
                    customActions = buildList {
                        add(CustomAccessibilityAction("Copy clean link") { onCopyClean(); true })
                        add(CustomAccessibilityAction("Copy original link") { onCopyOriginal(); true })
                        add(CustomAccessibilityAction("Share clean link") { onShare(); true })
                        if (onDelete != null) add(CustomAccessibilityAction("Delete from recent links") { onDelete(); true })
                    }
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 14.dp)
                    .clearAndSetSemantics { }
            ) {
                DomainMonogram(
                    domain = row.domain,
                    size = if (compact) 40.dp else 48.dp,
                    turn = { turn.value },
                    pop = { pop.value }
                )
                Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = row.domainWrapped,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedContent(
                        targetState = expanded,
                        transitionSpec = { motion.fadeThrough(reducedMotion) },
                        label = "rowSecondLine"
                    ) { open ->
                        if (open) {
                            Text(
                                text = provenance(link.source) + " · " + DateUtils.formatDateTime(
                                    context, link.timestamp,
                                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (row.path != null) {
                            Text(
                                text = row.path,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis
                            )
                        } else {
                            Text(
                                text = link.source.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (compact) TimeSlot(copied, timeLabel, MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.widthIn(min = 44.dp)
                ) {
                    AmountSlot(copied = copied, removed = removed)
                    if (!compact) TimeSlot(copied, timeLabel, MaterialTheme.typography.labelMedium)
                }
            }
        }

        AnimatedVisibility(
            visibleState = body,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(
                    start = if (compact) 12.dp else 16.dp,
                    end = if (compact) 12.dp else 16.dp,
                    bottom = if (compact) 12.dp else 16.dp,
                    top = 2.dp
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BeforeWell(link, variant, compact, onCopyOriginal)
                    AfterWell(link, variant)
                }
                CleanLinkActions(
                    copyLabel = if (compact) "Copy" else "Copy clean link",
                    onCopy = onCopyClean,
                    onShare = onShare,
                    shareContainer = scheme.secondaryContainer,
                    shareContent = scheme.onSecondaryContainer,
                    trailing = onDelete?.let { delete ->
                        {
                            SquareAction(
                                iconRes = R.drawable.ic_delete,
                                description = "Delete from recent links",
                                container = scheme.errorContainer,
                                content = scheme.onErrorContainer,
                                onClick = delete
                            )
                        }
                    }
                )
            }
        }
    }
}

/** The trackers removed, as a tracker-colored amount; a "sane" stamp lands here on copy. */
@Composable
private fun AmountSlot(copied: Boolean, removed: Int) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    AnimatedContent(
        targetState = copied,
        transitionSpec = {
            if (targetState && !reducedMotion) {
                (scaleIn(motion.fastSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.fastEffects)) togetherWith
                    fadeOut(motion.fastEffects)
            } else {
                motion.fadeThrough(reducedMotion)
            }
        },
        contentAlignment = Alignment.CenterEnd,
        label = "rowAmount"
    ) { isCopied ->
        when {
            isCopied -> CopiedStamp()
            removed > 0 -> Text(
                text = "−$removed",
                style = TextStyle(
                    fontFamily = DisplayNumberFont,
                    fontWeight = FontWeight(900),
                    // Grows with the font scale, but at most 1.3x
                    fontSize = (24f * min(fontScale, 1.3f) / fontScale).sp,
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

/** The time, or "Copied" for a moment after a copy. */
@Composable
private fun TimeSlot(copied: Boolean, timeLabel: String, style: TextStyle) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = copied,
        transitionSpec = { motion.fadeThrough(reducedMotion) },
        label = "rowTime"
    ) { isCopied ->
        Text(
            text = if (isCopied) "Copied" else timeLabel,
            style = style,
            fontWeight = if (isCopied) FontWeight.SemiBold else null,
            color = if (isCopied) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The hero's "sane" cookie with a tick, spinning into place. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CopiedStamp() {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val spin = remember { Animatable(if (reducedMotion) 0f else -45f) }
    LaunchedEffect(Unit) { spin.animateTo(0f, motion.fastSpatial) }
    Box(
        modifier = Modifier
            .size(32.dp)
            .graphicsLayer { rotationZ = spin.value }
            .clip(MaterialShapes.Cookie12Sided.toShape())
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

/**
 * The link as it arrived: each removed tracker struck through on a tracker-colored highlighter
 * where it sat. Trackers that can't be shown in place (cut off, decoded differently, or from
 * an unwrapped redirect) are listed as chips below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BeforeWell(link: RecentLink, variant: RecentRowVariant, compact: Boolean, onCopyOriginal: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val maxLines = if (variant == RecentRowVariant.Dashboard) 4 else 8
    val maxChips = if (variant == RecentRowVariant.Dashboard) 6 else 12
    val original = link.original

    val hostChanged = remember(link.id) {
        val before = linkHost(original)
        before != null && before != linkHost(link.clean)
    }
    val ranges = remember(link.id) { if (hostChanged) emptyList() else trackerRanges(original, link.removed) }
    val text = remember(link.id, scheme) {
        buildAnnotatedString {
            append(original)
            if (hostChanged) {
                // Unwrapped or swapped: the whole original is what went away
                addStyle(SpanStyle(color = scheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough), 0, original.length)
            } else {
                addStyle(SpanStyle(color = scheme.onSurfaceVariant), 0, original.length)
                Regex("""^https?://(?:www\.)?([^/?#\s]+)""", RegexOption.IGNORE_CASE).find(original)?.groups?.get(1)?.range?.let {
                    addStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Bold), it.first, it.last + 1)
                }
                ranges.forEach { r ->
                    addStyle(
                        SpanStyle(
                            color = scheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.LineThrough
                        ),
                        r.first,
                        r.last + 1
                    )
                }
            }
        }
    }

    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Trackers past the visible (ellipsized) end move to the chips
    val hiddenNames by remember(ranges) {
        derivedStateOf {
            val l = layout ?: return@derivedStateOf emptyList<String>()
            val visibleEnd = l.getLineEnd(l.lineCount - 1, visibleEnd = true)
            ranges.filter { it.first >= visibleEnd }.map { original.substring(it).substringBefore('=') }
        }
    }
    val chips = remember(link.id, hiddenNames) {
        val names = link.removed.filterNot { it.startsWith("redirect:") }
        val unplaced = if (hostChanged) {
            names + link.removed.filter { it.startsWith("redirect:") }
        } else {
            unplacedTrackers(link.removed, ranges, original)
        }
        (hiddenNames + unplaced).distinct()
    }
    val highlighter = scheme.tertiaryContainer

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Before",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                CopyOriginalPill(compact = compact, onClick = onCopyOriginal)
            }
            Box(
                Modifier.clearAndSetSemantics {
                    contentDescription = "Before: $original." +
                        if (link.removed.isEmpty()) "" else " Removed: " + link.removed.joinToString(", ") { it.removePrefix("redirect:") } + "."
                }
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layout = it },
                    modifier = Modifier.drawBehind {
                        val l = layout ?: return@drawBehind
                        if (ranges.isEmpty()) return@drawBehind
                        val visibleEnd = l.getLineEnd(l.lineCount - 1, visibleEnd = true)
                        val bleed = with(density) { 2.dp.toPx() }
                        val radius = with(density) { 6.dp.toPx() }
                        ranges.forEach { r ->
                            if (r.first >= visibleEnd) return@forEach
                            val end = min(r.last + 1, visibleEnd)
                            for (line in l.getLineForOffset(r.first)..l.getLineForOffset(end - 1)) {
                                val s = max(r.first, l.getLineStart(line))
                                val t = min(end, l.getLineEnd(line, visibleEnd = true))
                                if (t <= s) continue
                                // Edges from the glyphs themselves: an offset at a line break would
                                // resolve to the start of the next line
                                val x0 = l.getBoundingBox(s).left
                                val x1 = l.getBoundingBox(t - 1).right
                                drawRoundRect(
                                    color = highlighter,
                                    topLeft = Offset(min(x0, x1) - bleed, l.getLineTop(line)),
                                    size = Size(kotlin.math.abs(x1 - x0) + 2 * bleed, l.getLineBottom(line) - l.getLineTop(line)),
                                    cornerRadius = CornerRadius(radius)
                                )
                            }
                        }
                    }
                )
            }
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clearAndSetSemantics { }
                ) {
                    chips.take(maxChips).forEach { name ->
                        if (name.startsWith("redirect:")) {
                            TrackerChip(
                                text = redirectChipLabel(name),
                                struck = false,
                                container = scheme.secondaryContainer,
                                content = scheme.onSecondaryContainer
                            )
                        } else {
                            TrackerChip(text = name)
                        }
                    }
                    if (chips.size > maxChips) {
                        TrackerChip(
                            text = "+${chips.size - maxChips}",
                            struck = false,
                            container = scheme.surfaceContainerHighest,
                            content = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** "Copy" for the original link: a small pill in the Before well (icon only when compact). */
@Composable
internal fun CopyOriginalPill(compact: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PressableSurface(
        onClick = onClick,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurfaceVariant,
        restingCorner = 16,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = "Copy original link" }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = if (compact) 8.dp else 12.dp)
                .clearAndSetSemantics { }
        ) {
            PillIcon(R.drawable.ic_content_copy)
            if (!compact) {
                Spacer(Modifier.width(6.dp))
                Text("Copy", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PillIcon(@DrawableRes res: Int) {
    Icon(painter = painterResource(res), contentDescription = null, modifier = Modifier.size(16.dp))
}

/** The clean link, joined to the Before well: the result, in the clean-result color. */
@Composable
internal fun AfterWell(link: RecentLink, variant: RecentRowVariant) {
    val scheme = MaterialTheme.colorScheme
    val text = remember(link.id, scheme) {
        cleanLinkAnnotated(link.clean, muted = scheme.onPrimaryContainer, strong = scheme.onPrimaryContainer)
    }
    Surface(
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(text = "Clean link", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSansCode),
                    maxLines = if (variant == RecentRowVariant.Dashboard) 4 else 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Time of day for a recent link ("12:41 PM"), used for days before today on the page. */
fun recentTimeOfDay(context: Context, timestamp: Long): String =
    DateUtils.formatDateTime(context, timestamp, DateUtils.FORMAT_SHOW_TIME)
