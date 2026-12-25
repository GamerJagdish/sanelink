package com.sanelink.app.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.core.history.isRedirect
import com.sanelink.app.core.history.redirectChipLabel
import com.sanelink.app.ui.theme.GoogleSansCode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val LinkParts = Regex("""^(https?://)(www\.)?([^/?#\s]+)(.*)$""", RegexOption.IGNORE_CASE)

/**
 * A link with its host set apart, so it's easy to check where it goes: the scheme (and www)
 * in [muted], the host in [strong] bold, the rest in [strong] medium.
 */
internal fun cleanLinkAnnotated(link: String, muted: Color, strong: Color): AnnotatedString {
    val match = LinkParts.find(link)
    return buildAnnotatedString {
        if (match == null) {
            withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Medium)) { append(link) }
        } else {
            val (scheme, www, host, rest) = match.destructured
            withStyle(SpanStyle(color = muted)) { append(scheme + www) }
            withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Bold)) { append(host) }
            withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Medium)) { append(rest) }
        }
    }
}

/** Leading spaces are allowed: a link being typed, or shared with some around it, isn't trimmed. */
private val HostInText = Regex("""^\s*https?://(?:www\.)?([^/?#\s]+)""", RegexOption.IGNORE_CASE)

/**
 * A link before cleaning: its host set apart and each removed tracker in [ranges] struck through,
 * in the [rangeColor] for its index. With [hostChanged] the whole link is struck instead.
 */
internal fun beforeLinkAnnotated(
    original: String,
    ranges: List<IntRange>,
    hostChanged: Boolean,
    scheme: ColorScheme,
    rangeColor: (Int) -> Color = { scheme.onTertiaryContainer }
): AnnotatedString = buildAnnotatedString {
    append(original)
    if (hostChanged) {
        // Unwrapped or swapped: the whole original is what went away
        addStyle(SpanStyle(color = scheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough), 0, original.length)
        return@buildAnnotatedString
    }
    addStyle(SpanStyle(color = scheme.onSurfaceVariant), 0, original.length)
    HostInText.find(original)?.groups?.get(1)?.range?.let {
        addStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Bold), it.first, it.last + 1)
    }
    ranges.forEachIndexed { i, r ->
        if (r.first < 0 || r.last >= original.length) return@forEachIndexed
        addStyle(
            SpanStyle(color = rangeColor(i), fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.LineThrough),
            r.first,
            r.last + 1
        )
    }
}

/** Where the shown text ends: at its last character, or earlier when it's cut off with an ellipsis. */
internal fun TextLayoutResult.shownEnd(): Int = if (lineCount == 0) 0 else getLineEnd(lineCount - 1, visibleEnd = true)

/**
 * Paints the tracker highlighter behind [ranges] of a text laid out as [layout], each in the
 * [color] for its index, read only while drawing. Skipped while the text scrolls inside its
 * field (offsets would be off).
 */
internal fun Modifier.trackerHighlights(layout: () -> TextLayoutResult?, ranges: List<IntRange>, color: (Int) -> Color): Modifier =
    drawBehind {
        if (ranges.isEmpty()) return@drawBehind
        val l = layout() ?: return@drawBehind
        if (l.size.height > size.height + 1f) return@drawBehind
        val textLength = l.layoutInput.text.length
        val shownEnd = l.shownEnd()
        val bleed = 2.dp.toPx()
        val radius = CornerRadius(6.dp.toPx())
        ranges.forEachIndexed { i, r ->
            if (r.first >= shownEnd || r.last >= textLength) return@forEachIndexed
            val end = min(r.last + 1, shownEnd)
            for (line in l.getLineForOffset(r.first)..l.getLineForOffset(end - 1)) {
                val s = max(r.first, l.getLineStart(line))
                val t = min(end, l.getLineEnd(line, visibleEnd = true))
                if (t <= s) continue
                // Edges from the glyphs themselves: an offset at a line break would resolve to
                // the start of the next line
                val x0 = l.getBoundingBox(s).left
                val x1 = l.getBoundingBox(t - 1).right
                drawRoundRect(
                    color = color(i),
                    topLeft = Offset(min(x0, x1) - bleed, l.getLineTop(line)),
                    size = Size(abs(x1 - x0) + 2 * bleed, l.getLineBottom(line) - l.getLineTop(line)),
                    cornerRadius = radius
                )
            }
        }
    }

/**
 * A removed tracker: struck through, in the tracker color. [struck] off (with other colors) for
 * notes that aren't trackers, like "Unwrapped from Google".
 */
@Composable
internal fun TrackerChip(
    text: String,
    modifier: Modifier = Modifier,
    struck: Boolean = true,
    container: Color = MaterialTheme.colorScheme.tertiaryContainer,
    content: Color = MaterialTheme.colorScheme.onTertiaryContainer
) {
    Surface(shape = CircleShape, color = container, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                textDecoration = if (struck) TextDecoration.LineThrough else null
            ),
            fontFamily = GoogleSansCode,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * The removed entries a Before well can't strike in place ([names], from [trackerChips]): trackers
 * as struck chips, grey for the ones [muted] picks, and unwrapped redirects as notes. Past [max],
 * a count. Silent for TalkBack: the wells say what was removed themselves.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RemovedChips(names: List<String>, max: Int = Int.MAX_VALUE, muted: (String) -> Boolean = { false }) {
    if (names.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .padding(top = 8.dp)
            .clearAndSetSemantics { }
    ) {
        names.take(max).forEach { name ->
            when {
                isRedirect(name) -> TrackerChip(
                    text = redirectChipLabel(name),
                    struck = false,
                    container = scheme.secondaryContainer,
                    content = scheme.onSecondaryContainer
                )
                muted(name) -> TrackerChip(
                    text = name,
                    container = scheme.surfaceContainerHighest,
                    content = scheme.onSurfaceVariant
                )
                else -> TrackerChip(text = name)
            }
        }
        if (names.size > max) {
            TrackerChip(
                text = "+${names.size - max}",
                struck = false,
                container = scheme.surfaceContainerHighest,
                content = scheme.onSurfaceVariant
            )
        }
    }
}

/** The clean link, joined under a Before well: the result, in the clean-result color. */
@Composable
internal fun CleanLinkWell(clean: String, maxLines: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val text = remember(clean, scheme) {
        cleanLinkAnnotated(clean, muted = scheme.onPrimaryContainer, strong = scheme.onPrimaryContainer)
    }
    Surface(
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(text = "Clean link", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSansCode),
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A small action on a Before well, like "Copy" or "Paste": icon only when compact. */
@Composable
internal fun LinkPill(label: String, description: String, compact: Boolean, onClick: () -> Unit) {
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
                contentDescription = description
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
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
