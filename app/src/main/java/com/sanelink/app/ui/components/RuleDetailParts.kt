package com.sanelink.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.core.history.cleanPath
import com.sanelink.app.core.history.linkHost
import com.sanelink.app.core.history.redirectChipLabel
import com.sanelink.app.core.history.trackerRanges
import com.sanelink.app.core.history.unplacedTrackers
import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.ProviderRule
import com.sanelink.app.core.model.SanitizerResult
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.SaneLinkMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rollTransition
import com.sanelink.app.util.performClickHapticIfEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The built-in rule page: the Rules row it grew from, opened up. A masthead on the page
 * background (monogram, name, provenance, switch), then a raised sheet with "Try it", the
 * trackers and how the rule works, or, while editing, keep toggles and the add and swap fields.
 */

/** How long the page's container transform takes to land before the masthead turns a notch. */
private const val OpenNotchDelayMillis = 450L

/** Past this many chips the view's tracker cloud folds the rest behind "Show more". */
private const val TrackerCap = 24

/** Exceptions shown before "Show all". */
private const val SkipsCap = 3

private val NameStyle = TextStyle(
    fontFamily = DisplayFont,
    fontWeight = FontWeight(900),
    fontSize = 30.sp,
    lineHeight = 1.12.em,
    letterSpacing = (-0.5).sp
)

private val HeadStyle = TextStyle(
    fontFamily = DisplayFont,
    fontWeight = FontWeight(900),
    fontSize = 26.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.5).sp
)

// ---------------------------------------------------------------------------------------------
// Masthead
// ---------------------------------------------------------------------------------------------

/** Turns [key]'s monogram one notch forward (pops when its shape has no notch). */
private suspend fun NotchTurn.forward(key: String, motion: SaneLinkMotionScheme) {
    val step = monogramNotch(key)
    if (step == 0f) {
        pop.animateTo(1.06f, motion.fastSpatial)
        pop.animateTo(1f, motion.fastSpatial)
    } else {
        target += step
        turn.animateTo(target, motion.defaultSpatial)
    }
}

/**
 * The row's parts on the page background: the site's monogram (or the Every-site flower), the
 * name in display type, one provenance line and the same switch. In view mode the whole
 * masthead is the switch; while editing the switch steps aside and the line shows the edit.
 *
 * [onNameBottom] reports where the name ends, in the scrolling column, so the top bar can take
 * the name over once it has scrolled under it.
 */
@Composable
internal fun RuleMasthead(
    entry: CatalogEntry,
    everySite: Boolean,
    on: Boolean,
    editing: Boolean,
    showSwitch: Boolean,
    subline: AnnotatedString?,
    spoken: String,
    compact: Boolean,
    gutter: Dp,
    savedPulse: Int,
    onToggle: (Boolean) -> Unit,
    onNameBottom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val notch = rememberNotchTurn()
    val off = rememberOff(on)
    NotchOn(on, entry.monogramKey, { it }, notch)
    NotchOn(editing, entry.monogramKey, { it }, notch)
    // Lands in the pose its row takes while the page is open, so they read as one object
    LaunchedEffect(Unit) {
        if (reducedMotion) return@LaunchedEffect
        delay(OpenNotchDelayMillis)
        notch.forward(entry.monogramKey, motion)
    }
    var firstPulse by remember { mutableStateOf(true) }
    LaunchedEffect(savedPulse) {
        if (firstPulse) {
            firstPulse = false
            return@LaunchedEffect
        }
        if (reducedMotion) return@LaunchedEffect
        notch.pop.animateTo(1.08f, motion.fastSpatial)
        notch.pop.animateTo(1f, motion.fastSpatial)
    }

    val switchable = showSwitch && !editing
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed && switchable) 0.98f else 1f, motion.fastSpatial, label = "mastheadScale")

    // Where the name ends: the masthead's place in the column plus the name's place in it
    val places = remember { MastheadPlaces() }
    fun report() {
        val root = places.root ?: return
        val name = places.name ?: return
        if (!root.isAttached || !name.isAttached) return
        onNameBottom(root.positionInParent().y + root.localPositionOf(name, Offset.Zero).y + name.size.height)
    }

    val action = if (switchable) {
        Modifier
            .toggleable(value = on, interactionSource = interaction, indication = ripple(), role = Role.Switch, onValueChange = onToggle)
            .semantics {
                contentDescription = spoken
                stateDescription = if (on) "On" else "Off"
            }
    } else {
        Modifier.semantics(mergeDescendants = true) {
            heading()
            contentDescription = spoken
            if (editing) liveRegion = LiveRegionMode.Polite
        }
    }

    val badge: @Composable (Dp) -> Unit = { size ->
        // A logo, not text: its letter keeps to its shape at any font scale
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
            if (everySite) {
                EverySiteBadge(size, notch, off)
            } else {
                DomainMonogram(
                    domain = entry.monogramKey,
                    size = size,
                    turn = { notch.turn.value },
                    pop = { notch.pop.value },
                    muted = { off.value }
                )
            }
        }
    }
    val name: @Composable () -> Unit = {
        Text(
            text = entry.titleWrapped,
            style = NameStyle,
            color = scheme.onSurface,
            maxLines = 3,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 30.sp),
            modifier = Modifier
                .graphicsLayer { alpha = 1f - 0.4f * off.value }
                .onPlaced {
                    places.name = it
                    report()
                }
        )
    }
    val line: @Composable () -> Unit = {
        AnimatedContent(
            targetState = subline,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            contentKey = { it?.text },
            label = "mastheadSubline"
        ) { text ->
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
    val switchSlot: @Composable () -> Unit = {
        // A fixed slot, so the name's width never jumps when the switch steps aside
        Box(Modifier.size(52.dp, 48.dp), contentAlignment = Alignment.Center) {
            AnimatedVisibility(
                visible = !editing,
                enter = if (reducedMotion) fadeIn(motion.fastEffects) else
                    fadeIn(motion.defaultEffects) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.8f),
                exit = if (reducedMotion) fadeOut(motion.fastEffects) else
                    fadeOut(motion.fastEffects) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f)
            ) {
                ExpressiveSwitch(checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onPlaced {
                places.root = it
                report()
            }
            .padding(start = gutter, end = gutter - 4.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(28.dp))
            .then(action)
            .padding(4.dp)
    ) {
        Box(Modifier.clearAndSetSemantics { }) {
            if (compact) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        badge(56.dp)
                        Spacer(Modifier.weight(1f))
                        if (showSwitch) switchSlot()
                    }
                    Spacer(Modifier.height(12.dp))
                    name()
                    line()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    badge(64.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        name()
                        line()
                    }
                    if (showSwitch) {
                        Spacer(Modifier.width(12.dp))
                        switchSlot()
                    }
                }
            }
        }
    }
}

private class MastheadPlaces {
    var root: LayoutCoordinates? = null
    var name: LayoutCoordinates? = null
}

/** "Patched by SaneLink" / "Edited by you", or null for a rule nobody changed. */
internal fun ruleProvenance(bundled: Boolean, user: Boolean, scheme: androidx.compose.material3.ColorScheme): Pair<AnnotatedString, String>? {
    if (!bundled && !user) return null
    val plain = mutableListOf<String>()
    val text = buildAnnotatedString {
        if (bundled) token("Patched by SaneLink", SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.SemiBold), plain)
        if (user) token("Edited by you", SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold), plain)
    }
    return text to plain.joinToString(", ")
}

/**
 * The live diff of an edit against the built-in rule: "+2 added · 1 kept · opens on
 * ddinstagram.com", or "No changes yet". Returns the line and its words for TalkBack.
 */
internal fun patchDiff(
    fromCustom: Boolean,
    added: Int,
    kept: Int,
    swapTo: String?,
    scheme: androidx.compose.material3.ColorScheme
): Pair<AnnotatedString, String> {
    val shown = mutableListOf<String>()
    val spoken = mutableListOf<String>()
    val semi = FontWeight.SemiBold
    val text = buildAnnotatedString {
        if (fromCustom) {
            token("From your custom rule", SpanStyle(color = scheme.primary, fontWeight = semi), shown)
            spoken += "From your custom rule"
        }
        if (added > 0) {
            token("+$added added", SpanStyle(color = scheme.primary, fontWeight = semi), shown)
            spoken += "$added added"
        }
        if (kept > 0) {
            token("$kept kept", SpanStyle(color = scheme.onSurface, fontWeight = semi), shown)
            spoken += "$kept kept"
        }
        if (swapTo != null) {
            token("opens on $swapTo", SpanStyle(color = scheme.secondary, fontWeight = semi), shown)
            spoken += "opens on $swapTo"
        }
        if (shown.isEmpty()) {
            token("No changes yet", SpanStyle(color = scheme.onSurfaceVariant), shown)
            spoken += "No changes yet"
        }
    }
    return text to spoken.joinToString(", ")
}

// ---------------------------------------------------------------------------------------------
// Sheet heads
// ---------------------------------------------------------------------------------------------

private data class HeadTail(val amount: Int?, val check: Boolean)

/** A section's head on the sheet, the Recent links day header's look, with an optional amount. */
@Composable
internal fun RuleSheetHead(
    title: String,
    first: Boolean,
    gutter: Dp,
    amount: Int? = null,
    amountPrefix: String = "",
    amountColor: Color = MaterialTheme.colorScheme.tertiary,
    check: Boolean = false,
    spoken: String = title,
    live: Boolean = false,
    wrap: Boolean = false,
    minTitleSize: TextUnit = 16.sp
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = gutter + 8.dp, end = gutter + 4.dp, top = if (first) 4.dp else 28.dp, bottom = 12.dp)
            .clearAndSetSemantics {
                heading()
                contentDescription = spoken
                if (live) liveRegion = LiveRegionMode.Polite
            }
    ) {
        Text(
            text = title,
            style = HeadStyle,
            color = scheme.onSurface,
            maxLines = if (wrap || fontScale > 1.3f) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = minTitleSize, maxFontSize = 26.sp),
            modifier = Modifier.weight(1f)
        )
        AnimatedContent(
            targetState = HeadTail(amount, check),
            transitionSpec = { motion.rollTransition(up = (targetState.amount ?: 0) > (initialState.amount ?: 0), reducedMotion = reducedMotion) },
            contentAlignment = Alignment.CenterEnd,
            label = "headAmount"
        ) { tail ->
            when {
                tail.amount != null -> Text(
                    text = "$amountPrefix${tail.amount}",
                    style = TextStyle(
                        fontFamily = DisplayNumberFont,
                        fontWeight = FontWeight(900),
                        // Grows with the font scale, but at most 1.3x
                        fontSize = (26f * min(fontScale, 1.3f) / fontScale).sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = amountColor,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 12.dp)
                )
                tail.check -> Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = scheme.secondary,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(22.dp)
                )
                else -> Spacer(Modifier)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Try it
// ---------------------------------------------------------------------------------------------

/** Your last links this rule covers, then the example: tap one to try it. */
@Composable
internal fun SamplePills(
    links: List<CoveredLink>,
    everySite: Boolean,
    example: String,
    current: String?,
    gutter: Dp,
    onPick: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        items(links, key = { it.url }) { covered ->
            val domain = recentLinkDomain(covered.link)
            val time = relativeTime(covered.link.timestamp)
            val where = (linkHost(covered.url) ?: domain) +
                (cleanPath(covered.url)?.substringBefore('?')?.substringBefore('#')?.trimEnd('/').orEmpty())
            FilterPill(
                label = if (everySite) domain else shortPath(covered.url) ?: time,
                count = null,
                selected = current == covered.url,
                onClick = { onPick(covered.url) },
                spoken = "Try your link from ${time.replaceFirstChar { it.lowercaseChar() }}, $where",
                monogram = if (everySite) domain else null,
                unselectedContainer = scheme.surfaceContainerHighest
            )
        }
        item(key = "example") {
            FilterPill(
                label = "Example",
                count = null,
                selected = current == example,
                onClick = { onPick(example) },
                spoken = "Try the example",
                unselectedContainer = scheme.surfaceContainerHighest
            )
        }
    }
}

/** The host of the Before field's text, which is untrimmed: compiled once, not per keystroke. */
private val BEFORE_HOST = Regex("""^\s*https?://(?:www\.)?([^/?#\s]+)""", RegexOption.IGNORE_CASE)

/** The link with its host set apart and each removed tracker struck in the tracker color. */
private fun beforeLinkAnnotated(original: String, ranges: List<IntRange>, hostChanged: Boolean, scheme: androidx.compose.material3.ColorScheme): AnnotatedString =
    buildAnnotatedString {
        append(original)
        if (hostChanged) {
            // Unwrapped or swapped: the whole original is what went away
            addStyle(SpanStyle(color = scheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough), 0, original.length)
        } else {
            addStyle(SpanStyle(color = scheme.onSurfaceVariant), 0, original.length)
            BEFORE_HOST.find(original)?.groups?.get(1)?.range?.let {
                addStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Bold), it.first, it.last + 1)
            }
            ranges.forEach { r ->
                if (r.first < 0 || r.last >= original.length) return@forEach
                addStyle(
                    SpanStyle(color = scheme.onTertiaryContainer, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.LineThrough),
                    r.first,
                    r.last + 1
                )
            }
        }
    }

/**
 * Styles a field's text without changing it (OffsetMapping.Identity), and only while [styled]
 * is still for the text being shown, so styles never land on stale offsets.
 */
// The value-based field is the one that takes span styles from a transformation
@Suppress("DEPRECATION")
private class TrackerStyleTransformation(private val styled: AnnotatedString) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(if (styled.text == text.text) styled else text, OffsetMapping.Identity)

    override fun equals(other: Any?): Boolean = other is TrackerStyleTransformation && other.styled == styled

    override fun hashCode(): Int = styled.hashCode()
}

/**
 * Paints the tracker highlighter behind [ranges] of a text laid out as [layout], read only
 * while drawing. Skipped while the text scrolls inside its field (offsets would be off).
 */
private fun Modifier.trackerHighlights(layout: () -> TextLayoutResult?, ranges: List<IntRange>, color: Color): Modifier =
    drawBehind {
        if (ranges.isEmpty()) return@drawBehind
        val l = layout() ?: return@drawBehind
        if (l.size.height > size.height + 1f) return@drawBehind
        val textLength = l.layoutInput.text.length
        val visibleEnd = l.getLineEnd(l.lineCount - 1, visibleEnd = true)
        val bleed = 2.dp.toPx()
        val radius = 6.dp.toPx()
        ranges.forEach { r ->
            if (r.first >= visibleEnd || r.last >= textLength) return@forEach
            val end = min(r.last + 1, visibleEnd)
            for (line in l.getLineForOffset(r.first)..l.getLineForOffset(end - 1)) {
                val s = max(r.first, l.getLineStart(line))
                val t = min(end, l.getLineEnd(line, visibleEnd = true))
                if (t <= s) continue
                val x0 = l.getBoundingBox(s).left
                val x1 = l.getBoundingBox(t - 1).right
                drawRoundRect(
                    color = color,
                    topLeft = Offset(min(x0, x1) - bleed, l.getLineTop(line)),
                    size = Size(abs(x1 - x0) + 2 * bleed, l.getLineBottom(line) - l.getLineTop(line)),
                    cornerRadius = CornerRadius(radius)
                )
            }
        }
    }

/**
 * The link to try, editable: trackers this rule strips are struck where they sit on the
 * tracker highlighter, as on the Recent links page. [result] only styles the text it was
 * worked out for ([resultFor]); a pending one never paints on edited text.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditableBeforeWell(
    value: androidx.compose.ui.text.input.TextFieldValue,
    onValueChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit,
    result: SanitizerResult?,
    resultFor: String?,
    compact: Boolean,
    joined: Boolean,
    onPaste: () -> Unit,
    onDone: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val keyboard = LocalSoftwareKeyboardController.current
    val text = value.text
    val current = result?.takeIf { resultFor == text && text.isNotBlank() }
    val removed = current?.removedParameters.orEmpty()
    val hostChanged = current != null && current.wasModified &&
        linkHost(text.trim()).let { before -> before != null && before != linkHost(current.cleanText.trim()) }
    val ranges = remember(text, removed, hostChanged) {
        if (removed.isEmpty() || hostChanged) emptyList() else trackerRanges(text, removed)
    }
    val chips = remember(text, removed, ranges, hostChanged) {
        if (hostChanged) {
            (removed.filterNot { it.startsWith("redirect:") } + removed.filter { it.startsWith("redirect:") }).distinct()
        } else {
            unplacedTrackers(removed, ranges, text).distinct()
        }
    }
    val transformation = remember(text, ranges, hostChanged, scheme) {
        TrackerStyleTransformation(beforeLinkAnnotated(text, ranges, hostChanged, scheme))
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val bottom = animateDpAsState(if (joined) 6.dp else 28.dp, motion.fastSpatialSpec(), label = "beforeBottom")
    val wellColor = scheme.surfaceBright
    val removedSpoken = removed.joinToString(", ") { it.removePrefix("redirect:") }

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                shape = RoundedCornerShape(28.dp, 28.dp, bottom.value, bottom.value)
                clip = true
            }
            .drawBehind { drawRect(wellColor) }
            .padding(
                start = if (compact) 12.dp else 16.dp,
                end = if (compact) 8.dp else 12.dp,
                top = 8.dp,
                bottom = if (compact) 12.dp else 16.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = "Before",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { }
            )
            PastePill(compact = compact, onClick = onPaste)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = GoogleSansCode,
                color = scheme.onSurfaceVariant,
                lineBreak = LineBreak.Simple
            ),
            cursorBrush = SolidColor(scheme.primary),
            maxLines = 8,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            visualTransformation = transformation,
            onTextLayout = { layout = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp)
                .onFocusChanged { if (it.isFocused) keyboard?.show() }
                .trackerHighlights({ layout }, ranges, scheme.tertiaryContainer)
                .semantics {
                    contentDescription = if (removedSpoken.isEmpty()) "Link to try" else "Link to try. Removed: $removedSpoken"
                },
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) {
                        Text(
                            text = "Paste or type a link",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                    inner()
                }
            }
        )
        if (chips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clearAndSetSemantics { }
            ) {
                chips.forEach { name ->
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
            }
        }
    }
}

/** "Paste" for the link to try: the Before well's pill, icon only when compact. */
@Composable
private fun PastePill(compact: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PressableSurface(
        onClick = onClick,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurfaceVariant,
        restingCorner = 16,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Button
                contentDescription = "Paste a link"
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = if (compact) 8.dp else 12.dp)
                .clearAndSetSemantics { }
        ) {
            Icon(painter = painterResource(R.drawable.ic_content_copy), contentDescription = null, modifier = Modifier.size(16.dp))
            if (!compact) {
                Spacer(Modifier.width(6.dp))
                Text("Paste", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The clean link under the Before well; collapses while there is nothing to try. */
@Composable
internal fun AfterResultWell(clean: String?, label: String, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val shown = rememberExitingValue(clean)
    AnimatedVisibility(
        visible = clean != null,
        enter = motion.expandIn(reducedMotion),
        exit = motion.collapseOut(reducedMotion)
    ) {
        val text = remember(shown, scheme) {
            cleanLinkAnnotated(shown.orEmpty(), muted = scheme.onPrimaryContainer, strong = scheme.onPrimaryContainer)
        }
        Surface(
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 28.dp, bottomEnd = 28.dp),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clearAndSetSemantics { contentDescription = "$label: ${shown.orEmpty()}" }
        ) {
            Column(Modifier.padding(if (compact) 12.dp else 16.dp)) {
                AnimatedContent(
                    targetState = label,
                    transitionSpec = { motion.fadeThrough(reducedMotion) },
                    label = "afterLabel"
                ) { l ->
                    Text(
                        text = l,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
                Spacer(Modifier.height(4.dp))
                SelectionContainer {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSansCode, lineBreak = LineBreak.Simple),
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Trackers
// ---------------------------------------------------------------------------------------------

private enum class ChipKind { Stripped, Added, Kept }

/** A tracker chip that may wrap to two lines (long regex rules). */
@Composable
private fun ParamChip(text: String, container: Color, content: Color, struck: Boolean = true) {
    Surface(shape = RoundedCornerShape(16.dp), color = container, modifier = Modifier.clearAndSetSemantics { }) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = GoogleSansCode,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (struck) TextDecoration.LineThrough else null,
                lineBreak = LineBreak.Simple
            ),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/** A tracker you keep, shown read-only: neutral, squared off, with a tick. */
@Composable
private fun KeptChipStatic(text: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(10.dp), color = scheme.surfaceContainerHighest, contentColor = scheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { }) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp)) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = GoogleSansCode, fontWeight = FontWeight.SemiBold, lineBreak = LineBreak.Simple),
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}

/**
 * The view's tracker cloud: what the rule strips (struck, tracker color), what you added
 * (primary) and what you keep (neutral). Past 24 chips the rest folds behind "Show more".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrackerBlock(
    stripped: List<String>,
    added: List<String>,
    kept: List<String>,
    off: State<Float>,
    gutter: Dp,
    compact: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val all = remember(stripped, added, kept) {
        stripped.map { ChipKind.Stripped to it } + added.map { ChipKind.Added to it } + kept.map { ChipKind.Kept to it }
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded || all.size <= TrackerCap) all else all.take(TrackerCap)
    val summary = buildString {
        if (stripped.isNotEmpty()) append("Strips: ").append(stripped.joinToString(", ")).append(". ")
        if (added.isNotEmpty()) append("You added: ").append(added.joinToString(", ")).append(". ")
        if (kept.isNotEmpty()) append("You keep: ").append(kept.joinToString(", ")).append(".")
    }.trim()
    val rowColor = scheme.surfaceBright
    val sheetColor = scheme.surfaceContainerHigh
    Box(
        Modifier
            .padding(horizontal = gutter)
            .fillMaxWidth()
            .graphicsLayer {
                shape = RoundedCornerShape(RuleOuterCorner)
                clip = true
            }
            .drawBehind { drawRect(lerp(rowColor, sheetColor, 0.5f * off.value)) }
            .padding(if (compact) 12.dp else 16.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(motion.defaultSpatialSpec())
                .semantics { contentDescription = summary }
        ) {
            shown.forEach { (kind, param) ->
                when (kind) {
                    ChipKind.Stripped -> ParamChip(param, scheme.tertiaryContainer, scheme.onTertiaryContainer)
                    ChipKind.Added -> ParamChip(param, scheme.primaryContainer, scheme.onPrimaryContainer)
                    ChipKind.Kept -> KeptChipStatic(param)
                }
            }
            if (all.size > TrackerCap) {
                val rest = all.size - TrackerCap
                PressableSurface(
                    onClick = { expanded = !expanded },
                    color = scheme.surfaceContainerHighest,
                    contentColor = scheme.onSurfaceVariant,
                    restingCorner = 24,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics {
                            role = Role.Button
                            contentDescription = if (expanded) "Show fewer" else "Show $rest more trackers"
                        }
                ) {
                    Text(
                        text = if (expanded) "Show fewer" else "Show $rest more",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clearAndSetSemantics { }
                    )
                }
            }
        }
    }
}

/**
 * A built-in tracker in edit mode, a keep toggle: stripped, it's struck in the tracker color;
 * kept, it turns neutral, squares off and the strike retracts right to left. [wakeIndex]
 * staggers the wake as edit mode opens; each change of [popKey] pops it.
 */
@Composable
internal fun KeepChip(param: String, kept: Boolean, wakeIndex: Int, popKey: Int, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val container = animateColorAsState(
        if (kept) scheme.surfaceContainerHighest else scheme.tertiaryContainer, motion.defaultColorEffects, label = "keepContainer"
    )
    val content = animateColorAsState(
        if (kept) scheme.onSurfaceVariant else scheme.onTertiaryContainer, motion.defaultColorEffects, label = "keepContent"
    )
    val corner = animateDpAsState(if (kept) 10.dp else 20.dp, motion.fastSpatialSpec(), label = "keepCorner")
    val strike = remember { Animatable(if (kept) 0f else 1f) }
    LaunchedEffect(kept) {
        val target = if (kept) 0f else 1f
        if (reducedMotion) strike.snapTo(target) else strike.animateTo(target, motion.fastSpatial)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "keepPress")
    val wake = remember { Animatable(if (reducedMotion) 1f else 0.94f) }
    LaunchedEffect(Unit) {
        if (reducedMotion) return@LaunchedEffect
        delay(18L * min(wakeIndex, 16))
        wake.animateTo(1f, motion.fastSpatial)
    }
    val pop = remember { Animatable(1f) }
    PopOn(popKey, pop)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val wrapped = (layout?.lineCount ?: 1) > 1

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                val s = press.value * wake.value * pop.value
                scaleX = s
                scaleY = s
                shape = RoundedCornerShape(corner.value)
                clip = true
            }
            .drawBehind { drawRect(container.value) }
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Checkbox,
                onClickLabel = if (kept) "Strip" else "Keep",
                onClick = onToggle
            )
            .semantics {
                contentDescription = param
                stateDescription = if (kept) "Kept" else "Stripped"
                toggleableState = ToggleableState(kept)
            }
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { }) {
            AnimatedVisibility(
                visible = kept,
                enter = if (reducedMotion) fadeIn(motion.fastEffects) else
                    expandHorizontally(motion.fastSpatialSpec()) + fadeIn(motion.fastEffects),
                exit = if (reducedMotion) fadeOut(motion.fastEffects) else
                    shrinkHorizontally(motion.fastPageSpec()) + fadeOut(motion.fastEffects)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = content.value,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
            }
            Text(
                text = param,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GoogleSansCode,
                    fontWeight = FontWeight.SemiBold,
                    lineBreak = LineBreak.Simple,
                    // A wrapped regex is struck by its decoration; a one-liner by the drawn line
                    textDecoration = if (wrapped && !kept) TextDecoration.LineThrough else null
                ),
                color = content.value,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .drawWithContent {
                        drawContent()
                        val l = layout ?: return@drawWithContent
                        if (l.lineCount != 1) return@drawWithContent
                        val f = strike.value.coerceIn(0f, 1f)
                        if (f <= 0f) return@drawWithContent
                        val fontPx = l.layoutInput.style.fontSize.toPx()
                        val y = l.getLineBaseline(0) - fontPx * 0.3f
                        drawLine(
                            color = content.value,
                            start = Offset(0f, y),
                            end = Offset(l.size.width * f, y),
                            strokeWidth = max(1.dp.toPx(), fontPx * 0.08f)
                        )
                    }
            )
        }
    }
}

@Composable
private fun PopOn(popKey: Int, pop: Animatable<Float, *>) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(popKey) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (reducedMotion) return@LaunchedEffect
        pop.animateTo(1.08f, motion.fastSpatial)
        pop.animateTo(1f, motion.fastSpatial)
    }
}

/**
 * A tracker you added, in edit mode: primary and struck. It grows in when added. A tap calls
 * [onRemove] at once, so the rule drops it straight away; the caller then keeps showing it with
 * [leaving] set while it shrinks away, and [onGone] says when it has.
 */
@Composable
internal fun AddedChip(
    param: String,
    popKey: Int,
    leaving: Boolean = false,
    onRemove: () -> Unit,
    onGone: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = !leaving
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        snapshotFlow { visible.isIdle && !visible.currentState }.first { it }
        gone()
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "addedPress")
    val pop = remember { Animatable(1f) }
    PopOn(popKey, pop)
    val container = scheme.primaryContainer
    AnimatedVisibility(
        visibleState = visible,
        enter = if (reducedMotion) fadeIn(motion.fastEffects) else
            scaleIn(motion.fastSpatialSpec(), initialScale = 0.8f) + fadeIn(motion.fastEffects),
        exit = if (reducedMotion) fadeOut(motion.fastEffects) else
            scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f) + fadeOut(motion.fastEffects)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    val s = press.value * pop.value
                    scaleX = s
                    scaleY = s
                    shape = RoundedCornerShape(20.dp)
                    clip = true
                }
                .drawBehind { drawRect(container) }
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = "Remove"
                ) {
                    if (!leaving) {
                        onRemove()
                        scope.launch { context.performClickHapticIfEnabled() }
                    }
                }
                .semantics { contentDescription = "$param, added by you" }
                .heightIn(min = 40.dp)
                .padding(start = 14.dp, end = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { }) {
                Text(
                    text = param,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = GoogleSansCode,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.LineThrough,
                        lineBreak = LineBreak.Simple
                    ),
                    color = scheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 8.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** The add-a-tracker pill: a code-face well with the add button inside, and its feedback. */
@Composable
internal fun AddTrackerField(
    value: String,
    onValueChange: (String) -> Unit,
    feedback: AddFeedback,
    canAdd: Boolean,
    onAdd: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if (focused) scheme.primary else Color.Transparent, motion.fastColorEffects, label = "addEdge")
    val pill = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(pill)
                .drawBehind { drawRect(scheme.surfaceContainer) }
                .border(1.dp, edge, pill)
                .padding(start = 20.dp, end = 6.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = GoogleSansCode, color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused) keyboard?.show()
                    }
                    .semantics { contentDescription = "Tracker to add" },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = "Add a tracker, like ref_id",
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clearAndSetSemantics { }
                            )
                        }
                        inner()
                    }
                }
            )
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                AddButton(enabled = canAdd, onClick = onAdd)
            }
        }
        val shown = rememberExitingValue(feedback.takeIf { it != AddFeedback.None })
        AnimatedVisibility(
            visible = feedback != AddFeedback.None,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            Text(
                text = if (shown == AddFeedback.Invalid) "Not a valid name or pattern" else "Already stripped",
                style = MaterialTheme.typography.bodySmall,
                // A name that won't compile is a real input error
                color = if (shown == AddFeedback.Invalid) scheme.error else scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun AddButton(enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val container = animateColorAsState(if (enabled) scheme.primary else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "addBg")
    val content by animateColorAsState(if (enabled) scheme.onPrimary else scheme.onSurfaceVariant, motion.defaultColorEffects, label = "addFg")
    val scale = animateFloatAsState(if (pressed && enabled) 0.96f else 1f, motion.fastSpatial, label = "addScale")
    val corner = animateDpAsState(if (pressed && enabled) 16.dp else 22.dp, motion.fastSpatialSpec(), label = "addCorner")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            // A 48dp target around the 44dp button
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = RoundedCornerShape(corner.value)
                clip = true
            }
            .drawBehind { drawRect(container.value) }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "Add tracker" }
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// How it works
// ---------------------------------------------------------------------------------------------

private sealed interface Fact {
    data class WorksOn(val pattern: String) : Fact
    data class Skips(val exceptions: List<String>) : Fact
    data class Unwraps(val redirections: List<String>) : Fact
    data class CleansPaths(val rawRules: List<String>) : Fact
    data class OpensOn(val swap: DomainSwap) : Fact
}

/** A mechanism's leading circle: a neutral disc with its icon. */
@Composable
private fun FactLeading(@DrawableRes icon: Int, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .drawBehind { drawRect(scheme.surfaceContainerHighest) }
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/**
 * What the rule does, as segmented rows: where it works, what it skips, the links it unwraps,
 * the paths it cleans and the sites it opens links on. A monogram leads a row about a site,
 * a plain circle one about a mechanism.
 */
@Composable
internal fun HowItWorksRows(
    rule: ProviderRule,
    everySite: Boolean,
    guessedDomain: String?,
    off: State<Float>,
    gutter: Dp,
    compact: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val facts = remember(rule) {
        buildList {
            if (rule.urlPattern.isNotBlank()) add(Fact.WorksOn(rule.urlPattern))
            if (rule.exceptions.isNotEmpty()) add(Fact.Skips(rule.exceptions))
            if (rule.redirections.isNotEmpty()) add(Fact.Unwraps(rule.redirections))
            if (rule.rawRules.isNotEmpty()) add(Fact.CleansPaths(rule.rawRules))
            rule.frontendSwaps.forEach { add(Fact.OpensOn(it)) }
        }
    }
    val leadSize = if (compact) 36.dp else 40.dp
    val semi = SpanStyle(color = scheme.secondary, fontWeight = FontWeight.SemiBold)
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(horizontal = gutter)
    ) {
        facts.forEachIndexed { i, fact ->
            val interaction = remember { MutableInteractionSource() }
            RuleRowShell(
                index = i,
                count = facts.size,
                off = off,
                interaction = interaction,
                action = Modifier
                    .semantics(mergeDescendants = true) { }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                when (fact) {
                    is Fact.OpensOn -> DomainMonogram(
                        domain = fact.swap.to,
                        size = leadSize,
                        muted = { off.value },
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                    is Fact.WorksOn -> FactLeading(R.drawable.ic_link, leadSize)
                    is Fact.Skips -> FactLeading(R.drawable.ic_remove, leadSize)
                    is Fact.Unwraps -> FactLeading(R.drawable.ic_open_in_new, leadSize)
                    is Fact.CleansPaths -> FactLeading(R.drawable.ic_cleaning_services, leadSize)
                }
                Spacer(Modifier.width(14.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = 1f - 0.4f * off.value }
                ) {
                    val headline: AnnotatedString = when (fact) {
                        is Fact.WorksOn -> buildAnnotatedString {
                            append("Works on ")
                            when {
                                everySite -> append("every link")
                                guessedDomain != null -> withStyle(semi) { append(guessedDomain) }
                                else -> append("matching links")
                            }
                        }
                        is Fact.Skips -> AnnotatedString("Skips")
                        is Fact.Unwraps -> AnnotatedString("Unwraps links")
                        is Fact.CleansPaths -> AnnotatedString("Cleans paths")
                        is Fact.OpensOn -> buildAnnotatedString {
                            append("Opens on ")
                            withStyle(semi) { append(fact.swap.to) }
                        }
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    when (fact) {
                        is Fact.WorksOn -> FactValues(listOf(fact.pattern))
                        is Fact.Skips -> SkipValues(fact.exceptions)
                        is Fact.Unwraps -> FactValues(fact.redirections)
                        is Fact.CleansPaths -> FactValues(fact.rawRules)
                        is Fact.OpensOn -> FactValues(listOf("${fact.swap.from} → ${fact.swap.to}"))
                    }
                }
            }
        }
    }
}

@Composable
private fun FactValues(values: List<String>) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            values.forEach { v ->
                Text(
                    text = v,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode, lineBreak = LineBreak.Simple),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SkipValues(exceptions: List<String>) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.animateContentSize(motion.defaultSpatialSpec())) {
        FactValues(if (expanded) exceptions else exceptions.take(SkipsCap))
        if (exceptions.size > SkipsCap) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics {
                        contentDescription = if (expanded) "Show fewer" else "Show all ${exceptions.size} exceptions"
                    }
            ) {
                Text(
                    text = if (expanded) "Show fewer" else "Show all ${exceptions.size}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clearAndSetSemantics { }
                )
            }
        }
    }
}

/** The page's one reset: a neutral row; only its confirmation dialog uses the error color. */
@Composable
internal fun ResetRuleRow(onClick: () -> Unit, gutter: Dp) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val steady = remember { mutableFloatStateOf(0f) }
    RuleRowShell(
        index = 0,
        count = 1,
        off = steady,
        interaction = interaction,
        action = Modifier
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier.padding(horizontal = gutter)
    ) {
        FactLeading(R.drawable.ic_refresh, 40.dp)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Reset to built-in",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
    }
}
