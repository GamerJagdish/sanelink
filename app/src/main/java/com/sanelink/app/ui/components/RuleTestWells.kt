package com.sanelink.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanelink.app.core.history.linkHost
import com.sanelink.app.core.history.redirectChipLabel
import com.sanelink.app.core.history.trackerRanges
import com.sanelink.app.core.history.unplacedTrackers
import com.sanelink.app.ui.theme.GoogleSansCode
import kotlin.math.max
import kotlin.math.min

/*
 * The custom rule editor's live test: the Recent page's Before and After wells, with one change.
 * The Before well tells apart what the rule being written removes (the tracker color) from what
 * other rules remove (neutral grey). Kept apart from RecentLinkRow so the Recent page can't change.
 */

private const val TEST_MAX_LINES = 8
private const val TEST_MAX_CHIPS = 12
private val HOST_IN_LINK = Regex("""^https?://(?:www\.)?([^/?#\s]+)""", RegexOption.IGNORE_CASE)

private fun isRedirect(entry: String) = entry.startsWith("redirect:")

/**
 * The tested link as pasted, each removed tracker struck through on a highlighter where it sat:
 * the tracker color for names in [yours] (lower-case), neutral grey for the rest. Trackers that
 * can't be shown in place are chips below, in the same two tones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleTestBeforeWell(original: String, clean: String, removed: List<String>, yours: Set<String>) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val hostChanged = remember(original, clean) {
        val before = linkHost(original)
        before != null && before != linkHost(clean)
    }
    val ranges = remember(original, removed, hostChanged) { if (hostChanged) emptyList() else trackerRanges(original, removed) }
    // Each range's owner, decided once: this rule's or another's
    val mine = remember(original, ranges, yours) { ranges.map { original.substring(it).substringBefore('=').lowercase() in yours } }
    val text = remember(original, ranges, mine, hostChanged, scheme) {
        buildAnnotatedString {
            append(original)
            if (hostChanged) {
                // Unwrapped or swapped: the whole original is what went away
                addStyle(SpanStyle(color = scheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough), 0, original.length)
            } else {
                addStyle(SpanStyle(color = scheme.onSurfaceVariant), 0, original.length)
                HOST_IN_LINK.find(original)?.groups?.get(1)?.range?.let {
                    addStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Bold), it.first, it.last + 1)
                }
                ranges.forEachIndexed { i, r ->
                    addStyle(
                        SpanStyle(
                            color = if (mine[i]) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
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
    val hiddenNames by remember(original, ranges) {
        derivedStateOf {
            val l = layout ?: return@derivedStateOf emptyList<String>()
            val visibleEnd = l.getLineEnd(l.lineCount - 1, visibleEnd = true)
            ranges.filter { it.first >= visibleEnd }.map { original.substring(it).substringBefore('=') }
        }
    }
    val chips = remember(original, removed, ranges, hostChanged, hiddenNames) {
        val unplaced = if (hostChanged) {
            removed.filterNot(::isRedirect) + removed.filter(::isRedirect)
        } else {
            unplacedTrackers(removed, ranges, original)
        }
        (hiddenNames + unplaced).distinct()
    }
    val spoken = remember(original, removed, yours) {
        val names = removed.filterNot(::isRedirect)
        val byThis = names.filter { it.lowercase() in yours }
        val byOthers = names.filterNot { it.lowercase() in yours } + removed.filter(::isRedirect).map(::redirectChipLabel)
        buildString {
            append("Before: $original.")
            if (byThis.isNotEmpty()) append(" Removed by this rule: ${byThis.joinToString(", ")}.")
            if (byOthers.isNotEmpty()) append(" Removed by other rules: ${byOthers.joinToString(", ")}.")
        }
    }
    val yoursLight = scheme.tertiaryContainer
    val othersLight = scheme.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)) {
            Text(
                text = "Before",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                maxLines = TEST_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout = it },
                modifier = Modifier.drawBehind {
                    val l = layout ?: return@drawBehind
                    if (ranges.isEmpty() || l.lineCount == 0) return@drawBehind
                    val visibleEnd = l.getLineEnd(l.lineCount - 1, visibleEnd = true)
                    val bleed = with(density) { 2.dp.toPx() }
                    val radius = with(density) { 6.dp.toPx() }
                    ranges.forEachIndexed { i, r ->
                        if (r.first >= visibleEnd) return@forEachIndexed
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
                                color = if (mine[i]) yoursLight else othersLight,
                                topLeft = Offset(min(x0, x1) - bleed, l.getLineTop(line)),
                                size = Size(kotlin.math.abs(x1 - x0) + 2 * bleed, l.getLineBottom(line) - l.getLineTop(line)),
                                cornerRadius = CornerRadius(radius)
                            )
                        }
                    }
                }
            )
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    chips.take(TEST_MAX_CHIPS).forEach { name ->
                        when {
                            isRedirect(name) -> TrackerChip(
                                text = redirectChipLabel(name),
                                struck = false,
                                container = scheme.secondaryContainer,
                                content = scheme.onSecondaryContainer
                            )
                            name.lowercase() in yours -> TrackerChip(text = name)
                            else -> TrackerChip(
                                text = name,
                                container = scheme.surfaceContainerHighest,
                                content = scheme.onSurfaceVariant
                            )
                        }
                    }
                    if (chips.size > TEST_MAX_CHIPS) {
                        TrackerChip(
                            text = "+${chips.size - TEST_MAX_CHIPS}",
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

/** The clean link, joined under the Before well, in the clean-result color. */
@Composable
internal fun RuleTestAfterWell(clean: String) {
    val scheme = MaterialTheme.colorScheme
    val text = remember(clean, scheme) {
        cleanLinkAnnotated(clean, muted = scheme.onPrimaryContainer, strong = scheme.onPrimaryContainer)
    }
    Surface(
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Clean link: $clean" }
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(text = "Clean link", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSansCode),
                    maxLines = TEST_MAX_LINES,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A link nothing changed: one plain well, nothing celebrated. */
@Composable
internal fun RuleTestUnchangedWell(link: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Unchanged: $link" }
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)) {
            Text(
                text = "Unchanged",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = link,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                color = scheme.onSurface,
                maxLines = TEST_MAX_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
