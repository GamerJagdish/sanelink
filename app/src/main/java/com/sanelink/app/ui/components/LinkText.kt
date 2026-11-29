package com.sanelink.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sanelink.app.ui.theme.GoogleSansCode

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
