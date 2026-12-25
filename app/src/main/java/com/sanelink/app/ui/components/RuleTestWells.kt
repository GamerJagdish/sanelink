package com.sanelink.app.ui.components

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanelink.app.core.history.hostChanged
import com.sanelink.app.core.history.isRedirect
import com.sanelink.app.core.history.redirectChipLabel
import com.sanelink.app.core.history.trackerChips
import com.sanelink.app.core.history.trackerRanges
import com.sanelink.app.ui.theme.GoogleSansCode

/*
 * The custom rule editor's live test: the Recent page's Before and After wells, with one change.
 * The Before well tells apart what the rule being written removes (the tracker color) from what
 * other rules remove (neutral grey). The layout is kept apart from RecentLinkRow so neither page
 * changes with the other; only the drawing and text pieces in LinkText.kt are shared.
 */

private const val TEST_MAX_LINES = 8
private const val TEST_MAX_CHIPS = 12

/**
 * The tested link as pasted, each removed tracker struck through on a highlighter where it sat:
 * the tracker color for names in [yours] (lower-case), neutral grey for the rest. Trackers that
 * can't be shown in place are chips below, in the same two tones.
 */
@Composable
internal fun RuleTestBeforeWell(original: String, clean: String, removed: List<String>, yours: Set<String>) {
    val scheme = MaterialTheme.colorScheme

    val movedHost = remember(original, clean) { hostChanged(original, clean) }
    val ranges = remember(original, removed, movedHost) { if (movedHost) emptyList() else trackerRanges(original, removed) }
    // Each range's owner, decided once: this rule's or another's
    val mine = remember(original, ranges, yours) { ranges.map { original.substring(it).substringBefore('=').lowercase() in yours } }
    val text = remember(original, ranges, mine, movedHost, scheme) {
        beforeLinkAnnotated(original, ranges, movedHost, scheme) { i ->
            if (mine[i]) scheme.onTertiaryContainer else scheme.onSurfaceVariant
        }
    }

    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Trackers past the visible (ellipsized) end move to the chips
    val chips by remember(original, removed, ranges) {
        derivedStateOf { trackerChips(original, removed, ranges, layout?.shownEnd() ?: original.length) }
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
                modifier = Modifier.trackerHighlights({ layout }, ranges) { i ->
                    if (mine[i]) scheme.tertiaryContainer else scheme.surfaceContainerHighest
                }
            )
            RemovedChips(chips, max = TEST_MAX_CHIPS, muted = { it.lowercase() !in yours })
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
