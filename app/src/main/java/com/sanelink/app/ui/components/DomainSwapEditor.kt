package com.sanelink.app.ui.components

import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.core.sanitizer.DomainSwapper
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme

/**
 * Well-known alternative frontends, offered as one-tap suggestions. Only used to prefill the
 * "Open on" field; users can type any domain.
 */
val KnownFrontends: Map<String, List<String>> = mapOf(
    "instagram.com" to listOf("ddinstagram.com"),
    "reddit.com" to listOf("rxddit.com", "redlib.catsarch.com"),
    "twitter.com" to listOf("fixupx.com", "fxtwitter.com", "vxtwitter.com"),
    "x.com" to listOf("fixupx.com", "fxtwitter.com", "vxtwitter.com"),
    "tiktok.com" to listOf("vxtiktok.com"),
    "youtube.com" to listOf("yewtu.be"),
)

/** Result of validating the two domain fields. */
data class DomainSwapInput(
    val from: String?,
    val to: String?,
    /** Nothing typed in the target field. Text that isn't a website is not empty. */
    val toBlank: Boolean = to == null
) {
    /** No swap asked for: the target field is blank. */
    val isEmpty: Boolean get() = toBlank
    val isValid: Boolean get() = from != null && to != null && from != to
}

fun parseDomainSwapInput(fromText: String, toText: String): DomainSwapInput = DomainSwapInput(
    from = DomainSwapper.normalizeDomain(fromText),
    to = if (toText.isBlank()) null else DomainSwapper.normalizeDomain(toText),
    toBlank = toText.isBlank()
)

/** Why "Links on" stops the swap from saving, or null when it doesn't. */
fun swapFromError(fromText: String, parsed: DomainSwapInput): String? = when {
    fromText.isNotBlank() && parsed.from == null -> "Enter a website like instagram.com"
    // "Open on" is filled in, so the swap needs a site to start from
    fromText.isBlank() && !parsed.toBlank -> "Enter the website these links are on"
    else -> null
}

/**
 * "Open links on a different site" editor: two plain domain fields, no regex.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainSwapEditor(
    fromText: String,
    onFromChange: (String) -> Unit,
    toText: String,
    onToChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val motionScheme = LocalMotionScheme.current
    val parsed = parseDomainSwapInput(fromText, toText)
    val fromErrorText = swapFromError(fromText, parsed)
    // An error collapsing away keeps its words until it's gone
    val shownFromError = rememberExitingValue(fromErrorText)
    val toError = toText.isNotBlank() && (parsed.to == null || parsed.to == parsed.from)
    val suggestions = parsed.from?.let { KnownFrontends[it] }.orEmpty()

    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            DomainField(
                value = fromText,
                onValueChange = onFromChange,
                label = "Links on",
                placeholder = "instagram.com",
                isError = fromErrorText != null,
                errorText = shownFromError.orEmpty()
            )

            // Connector badge between the fields
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val active = parsed.isValid
                val badgeColor by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    motionScheme.defaultColorEffects,
                    label = "swapBadgeColor"
                )
                val iconColor by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    motionScheme.fastColorEffects,
                    label = "swapBadgeIcon"
                )
                val rotation by animateFloatAsState(if (active) 90f else 0f, motionScheme.defaultSpatial, label = "swapBadgeRotation")
                Box(
                    modifier = Modifier
                        .padding(vertical = 6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_swap_horiz),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = rotation }
                    )
                }
            }

            DomainField(
                value = toText,
                onValueChange = onToChange,
                label = "Open on",
                placeholder = suggestions.firstOrNull() ?: "oginstagram.com",
                isError = toError,
                errorText = if (parsed.to != null && parsed.to == parsed.from) {
                    "Pick a different website"
                } else {
                    "Enter a website like oginstagram.com"
                },
                imeAction = ImeAction.Done
            )

            AnimatedVisibility(
                visible = suggestions.isNotEmpty(),
                enter = motionScheme.expandIn(rememberReducedMotion()),
                exit = motionScheme.collapseOut(rememberReducedMotion())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    suggestions.forEach { domain ->
                        FilterPill(
                            label = domain,
                            count = null,
                            selected = parsed.to == domain,
                            onClick = { onToChange(domain) },
                            spoken = "Open on $domain",
                            monogram = domain
                        )
                    }
                }
            }
        }
    }
}

/**
 * A domain field as a pill well: its label inside above the text, a primary edge while focused,
 * and the error edge and text (real input errors) when the domain isn't valid.
 */
@Composable
private fun DomainField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isError: Boolean,
    errorText: String,
    imeAction: ImeAction = ImeAction.Next
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(
        when {
            isError -> scheme.error
            focused -> scheme.primary
            else -> Color.Transparent
        },
        motion.fastColorEffects,
        label = "domainFieldEdge"
    )
    val pillShape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.trim()) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = GoogleSansCode,
                color = scheme.onSurface
            ),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = imeAction,
                autoCorrectEnabled = false
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = label
                    if (isError) error(errorText)
                },
            decorationBox = { inner ->
                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(pillShape)
                        .background(scheme.surfaceContainer)
                        .border(1.dp, edge, pillShape)
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isError) scheme.error else scheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = GoogleSansCode),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clearAndSetSemantics { }
                            )
                        }
                        inner()
                    }
                }
            }
        )
        AnimatedVisibility(
            visible = isError,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.error,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp)
            )
        }
    }
}
