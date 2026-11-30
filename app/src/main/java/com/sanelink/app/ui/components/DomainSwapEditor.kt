package com.sanelink.app.ui.components

import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.OutlinedTextField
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
 *
 * @param fromEditable false when the source domain comes from elsewhere (a custom rule's
 *   website field); it is then shown read-only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainSwapEditor(
    fromText: String,
    onFromChange: (String) -> Unit,
    toText: String,
    onToChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fromEditable: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    shape: Shape = RoundedCornerShape(24.dp),
    // Pill text wells with the label inside, and the suggestions as filter pills
    pillFields: Boolean = false,
    // The "from/… → to/…" line; off where the swapped link is already shown live
    showPreview: Boolean = true
) {
    val motionScheme = LocalMotionScheme.current
    val parsed = parseDomainSwapInput(fromText, toText)
    val fromErrorText = swapFromError(fromText, parsed)
    // An error collapsing away keeps its words until it's gone
    val shownFromError = rememberExitingValue(fromErrorText)
    val toError = toText.isNotBlank() && (parsed.to == null || parsed.to == parsed.from)
    val known = parsed.from?.let { KnownFrontends[it] }.orEmpty()
    // Pills keep the picked one in place (filled); plain chips drop it
    val suggestions = if (pillFields) known else known.filter { it != parsed.to }

    Surface(
        shape = shape,
        color = containerColor,
        border = border,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            DomainField(
                value = fromText,
                onValueChange = onFromChange,
                label = "Links on",
                placeholder = "instagram.com",
                isError = fromErrorText != null,
                errorText = shownFromError.orEmpty(),
                readOnly = !fromEditable,
                pill = pillFields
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
                imeAction = ImeAction.Done,
                pill = pillFields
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
                        if (pillFields) {
                            FilterPill(
                                label = domain,
                                count = null,
                                selected = parsed.to == domain,
                                onClick = { onToChange(domain) },
                                spoken = "Open on $domain",
                                monogram = domain
                            )
                        } else {
                            SuggestionChip(text = domain, onClick = { onToChange(domain) })
                        }
                    }
                }
            }

            // Plain-language preview: example.com/path → new.com/path
            AnimatedVisibility(
                visible = showPreview && parsed.isValid,
                enter = motionScheme.expandIn(rememberReducedMotion()),
                exit = motionScheme.collapseOut(rememberReducedMotion())
            ) {
                Text(
                    text = "${parsed.from}/… → ${parsed.to}/…\nThe rest of the link stays the same. Trackers are removed first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun DomainField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isError: Boolean,
    errorText: String,
    readOnly: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    pill: Boolean = false
) {
    if (pill) {
        PillDomainField(value, onValueChange, label, placeholder, isError, errorText, readOnly, imeAction)
        return
    }
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.trim()) },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        isError = isError,
        readOnly = readOnly,
        enabled = !readOnly || value.isNotBlank(),
        supportingText = if (isError) {
            { Text(errorText) }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = GoogleSansCode,
            color = MaterialTheme.colorScheme.onSurface
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = imeAction,
            autoCorrectEnabled = false
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * A domain field as a pill well: its label inside above the text, a primary edge while focused,
 * and the error edge and text (real input errors) when the domain isn't valid.
 */
@Composable
private fun PillDomainField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isError: Boolean,
    errorText: String,
    readOnly: Boolean,
    imeAction: ImeAction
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
            readOnly = readOnly,
            enabled = !readOnly || value.isNotBlank(),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = GoogleSansCode,
                color = if (readOnly) scheme.onSurfaceVariant else scheme.onSurface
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

/** Small tonal chip with the shared squash + drag-wobble press feel. */
@Composable
fun SuggestionChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val motionScheme = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleX by animateFloatAsState(if (pressed) 0.96f else 1f, motionScheme.fastSpatial, label = "chipScaleX")
    val scaleY by animateFloatAsState(if (pressed) 0.9f else 1f, motionScheme.fastSpatial, label = "chipScaleY")
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .graphicsLayer {
                this.scaleX = scaleX
                this.scaleY = scaleY
            }
            .expressiveDragWobble()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
