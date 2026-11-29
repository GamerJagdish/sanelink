package com.sanelink.app.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.core.model.SanitizerResult
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.delayed
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.rollTransition
import com.sanelink.app.util.performClickHapticIfEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the tester shows, worked out from the input and the result. */
private sealed interface TestState {
    data object Empty : TestState
    data object NoLink : TestState
    data object AlreadySane : TestState
    data class Cleaned(val count: Int) : TestState
}

private val LinkPattern = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

/** Chips shown before the rest collapse into "+N". */
private const val MaxChips = 8

private fun testStateOf(input: String, result: SanitizerResult?): TestState = when {
    input.isBlank() -> TestState.Empty
    !LinkPattern.containsMatchIn(input) -> TestState.NoLink
    result == null || !result.wasModified -> TestState.AlreadySane
    else -> TestState.Cleaned(result.removedParameters.size)
}

/** Display text: heavy, wide, round. */
private fun displayStyle(size: TextUnit) = TextStyle(
    fontFamily = DisplayFont,
    fontWeight = FontWeight(900),
    fontSize = size,
    lineHeight = size * 1.1f,
    letterSpacing = (-0.5).sp
)

/**
 * "Test & clean": paste a link and see what it hides. Always on primary container, the tool's
 * own color. A library shape stamp morphs with the verdict (Gem while waiting, the trackers'
 * burst when trackers go, the hero's sane cookie when there's nothing to strip), the verdict
 * is set in display type, removed trackers appear as struck-through chips in the tracker
 * color, and the clean link sits in a bright well with Copy and Share.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TestAndCleanCard(
    inputText: String,
    onInputChanged: (String) -> Unit,
    result: SanitizerResult?,
    onCopyClean: (String) -> Unit,
    onShare: (String) -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val state = testStateOf(inputText, result)

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints {
            val narrow = maxWidth < 340.dp
            val largeText = LocalDensity.current.fontScale > 1.3f
            // The short "Copy" label: narrow screens, or text too large for the long one
            val compactLabels = maxWidth < 300.dp || largeText
            Column(Modifier.padding(if (narrow) 16.dp else 20.dp)) {
                // Header: the morphing stamp and the title
                Row(
                    modifier = Modifier.heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TesterStamp(state)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Test & clean",
                        style = displayStyle(24.sp),
                        // Large text: wrap rather than cut the title off
                        maxLines = if (largeText) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 24.sp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                }

                Spacer(Modifier.height(14.dp))
                LinkField(inputText = inputText, onInputChanged = onInputChanged)
                Spacer(Modifier.height(10.dp))
                PasteButton(emphasized = state == TestState.Empty, onPaste = onPaste)

                // Everything below the field keeps what it showed while collapsing after Clear
                val shownState = rememberExitingValue(state.takeIf { it != TestState.Empty }) ?: TestState.NoLink
                val shownResult = rememberExitingValue(result.takeIf { state != TestState.Empty })
                AnimatedVisibility(
                    visible = state != TestState.Empty,
                    enter = motion.expandIn(reducedMotion),
                    exit = motion.collapseOut(reducedMotion)
                ) {
                    Column(Modifier.padding(top = 16.dp)) {
                        Verdict(shownState)

                        val chips = (shownState as? TestState.Cleaned)?.takeIf { it.count > 0 }
                            ?.let { shownResult?.removedParameters }
                        AnimatedVisibility(
                            visible = chips != null,
                            enter = motion.expandIn(reducedMotion),
                            exit = motion.collapseOut(reducedMotion)
                        ) {
                            val shownChips = rememberExitingValue(chips).orEmpty()
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .clearAndSetSemantics {
                                        contentDescription = "Removed: " + shownChips.joinToString(", ")
                                    }
                            ) {
                                shownChips.take(MaxChips).forEachIndexed { i, param ->
                                    TrackerChip(
                                        text = param,
                                        modifier = Modifier.animateEnterExit(
                                            enter = scaleIn(motion.fastSpatialSpec(), initialScale = 0.8f) +
                                                fadeIn(motion.fastEffects.delayed(25 * i))
                                        )
                                    )
                                }
                                if (shownChips.size > MaxChips) {
                                    Surface(shape = CircleShape, color = scheme.surfaceContainerLowest) {
                                        Text(
                                            text = "+${shownChips.size - MaxChips}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val clean = shownResult?.cleanText
                        // Each part holds what it showed while it collapses (only fed while visible)
                        val wellVisible = shownState is TestState.Cleaned && clean != null
                        val wellLink = rememberExitingValue(clean.takeIf { wellVisible })
                        AnimatedVisibility(
                            visible = wellVisible,
                            enter = motion.expandIn(reducedMotion),
                            exit = motion.collapseOut(reducedMotion)
                        ) {
                            CleanLinkWell(wellLink.orEmpty())
                        }

                        val actionsVisible = (shownState is TestState.Cleaned || shownState == TestState.AlreadySane) && clean != null
                        val actions = rememberExitingValue(
                            if (actionsVisible && clean != null) {
                                clean to when {
                                    compactLabels -> "Copy"
                                    shownState is TestState.Cleaned -> "Copy clean link"
                                    else -> "Copy link"
                                }
                            } else null
                        )
                        AnimatedVisibility(
                            visible = actionsVisible,
                            enter = motion.expandIn(reducedMotion),
                            exit = motion.collapseOut(reducedMotion)
                        ) {
                            val (link, label) = actions ?: ("" to "Copy")
                            Actions(
                                copyLabel = label,
                                onCopy = { onCopyClean(link) },
                                onShare = { onShare(link) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The tester's stamp: Gem while waiting, the trackers' burst when trackers go, the hero's sane
 * cookie when there's nothing to strip. Its own scope, so its color animations don't recompose
 * the rest of the card.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TesterStamp(state: TestState) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val cleaned = state is TestState.Cleaned
    val stampColor by animateColorAsState(
        if (cleaned) scheme.tertiary else scheme.primary,
        motion.defaultColorEffects,
        label = "stampColor"
    )
    val stampIconColor by animateColorAsState(
        if (cleaned) scheme.onTertiary else scheme.onPrimary,
        motion.defaultColorEffects,
        label = "stampIcon"
    )
    MorphingShape(
        shape = when (state) {
            is TestState.Cleaned -> MaterialShapes.SoftBurst
            TestState.AlreadySane -> MaterialShapes.Cookie12Sided
            else -> MaterialShapes.Gem
        },
        color = stampColor,
        modifier = Modifier.size(48.dp)
    ) {
        AnimatedContent(
            targetState = state == TestState.AlreadySane,
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "stampIcon"
        ) { sane ->
            Icon(
                painter = painterResource(if (sane) R.drawable.ic_check else R.drawable.ic_auto_fix_high),
                contentDescription = null,
                tint = stampIconColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** The input: a pill-shaped well while it is one line, softening as it wraps. */
@Composable
private fun LinkField(inputText: String, onInputChanged: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Not keyed on inputText: re-creating it on every keystroke moved the cursor to the end.
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = inputText, selection = TextRange(inputText.length)))
    }
    // Last text this field reported. inputText can lag a keystroke or two behind while
    // typing fast; only values we did not send (Paste Link, clear) are external changes.
    var lastReportedText by remember { mutableStateOf(inputText) }

    LaunchedEffect(inputText) {
        if (inputText != lastReportedText) {
            lastReportedText = inputText
            textFieldValue = TextFieldValue(text = inputText, selection = TextRange(inputText.length))
        }
    }

    OutlinedTextField(
        value = textFieldValue,
        onValueChange = { newValue ->
            textFieldValue = newValue
            if (newValue.text != lastReportedText) {
                lastReportedText = newValue.text
                onInputChanged(newValue.text)
            }
        },
        placeholder = {
            Text(
                "Paste a link to see what it hides",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = inputText.isNotEmpty(),
                enter = scaleIn(motion.fastSpatialSpec(), initialScale = 0.6f) + fadeIn(motion.fastEffects),
                exit = fadeOut(motion.fastEffects)
            ) {
                IconButton(onClick = { onInputChanged("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Clear link",
                        tint = scheme.onSurfaceVariant
                    )
                }
            }
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = GoogleSansCode,
            color = scheme.onSurface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    keyboardController?.show()
                }
            }
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    keyboardController?.show()
                }
            },
        shape = RoundedCornerShape(28.dp),
        maxLines = 3,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerLowest,
            unfocusedContainerColor = scheme.surfaceContainerLowest,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = scheme.primary,
            cursorColor = scheme.primary
        )
    )
}

/** The verdict in display type. Fades through only when the kind of verdict changes. */
@Composable
private fun Verdict(state: TestState) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = state,
        contentKey = { it::class },
        transitionSpec = { motion.fadeThrough(reducedMotion) },
        label = "verdict",
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) { s ->
        when {
            s is TestState.Cleaned && s.count > 0 -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = if (s.count == 1) "1 tracker removed" else "${s.count} trackers removed"
                }
            ) {
                AnimatedContent(
                    targetState = s.count,
                    transitionSpec = { motion.rollTransition(up = targetState > initialState, reducedMotion = reducedMotion) },
                    label = "verdictCount"
                ) { count ->
                    Text(
                        text = count.toString(),
                        style = TextStyle(
                            fontFamily = DisplayNumberFont,
                            fontWeight = FontWeight(900),
                            fontSize = 52.sp,
                            lineHeight = 52.sp,
                            letterSpacing = (-1.5).sp
                        ),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(text = if (s.count == 1) "tracker" else "trackers", style = displayStyle(20.sp), maxLines = 1)
                    Text(text = "gone", style = displayStyle(20.sp), maxLines = 1)
                }
            }
            else -> {
                val (title, body) = when (s) {
                    is TestState.Cleaned -> "Cleaned up" to "The link was rewritten clean."
                    TestState.AlreadySane -> "Already sane" to "Nothing to strip from this link."
                    else -> "No link here" to "Paste a full link, like https://…"
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = displayStyle(24.sp),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 24.sp)
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

/** A removed tracker: struck through, in the tracker color. */
@Composable
private fun TrackerChip(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = scheme.tertiaryContainer, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.LineThrough),
            fontFamily = GoogleSansCode,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onTertiaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/** The clean link in a bright well, the host set apart so it's easy to check. */
@Composable
private fun CleanLinkWell(link: String) {
    val scheme = MaterialTheme.colorScheme
    val text = remember(link, scheme) {
        val match = Regex("""^(https?://)(www\.)?([^/?#\s]+)(.*)$""", RegexOption.IGNORE_CASE).find(link)
        buildAnnotatedString {
            if (match == null) {
                withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Medium)) { append(link) }
            } else {
                val (scheme_, www, host, rest) = match.destructured
                withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(scheme_ + www) }
                withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Bold)) { append(host) }
                withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Medium)) { append(rest) }
            }
        }
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "Clean link",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSansCode),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Paste Link, right under the field. The card's main action while it's empty (filled primary);
 * once there's a result it steps back to tonal, so Copy is the one that stands out.
 */
@Composable
private fun PasteButton(emphasized: Boolean, onPaste: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val container by animateColorAsState(
        if (emphasized) scheme.primary else scheme.surfaceContainerLowest,
        motion.defaultColorEffects,
        label = "pasteContainer"
    )
    val content by animateColorAsState(
        if (emphasized) scheme.onPrimary else scheme.primary,
        motion.defaultColorEffects,
        label = "pasteContent"
    )
    PressableSurface(
        onClick = onPaste,
        color = container,
        contentColor = content,
        restingCorner = 28,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_content_copy),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Paste link",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Copy (wide, filled) and Share (square): a button pair of different widths. */
@Composable
private fun Actions(copyLabel: String, onCopy: () -> Unit, onShare: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(copiedAt) {
        if (copiedAt > 0L) {
            delay(1600)
            copiedAt = 0L
        }
    }
    val copied = copiedAt > 0L

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        PressableSurface(
            onClick = {
                onCopy()
                copiedAt = System.currentTimeMillis()
                scope.launch { context.performClickHapticIfEnabled() }
            },
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            restingCorner = 28,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AnimatedContent(copied, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "copyIcon") { done ->
                    Icon(
                        painter = painterResource(if (done) R.drawable.ic_check else R.drawable.ic_content_copy),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                AnimatedContent(copied, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "copyLabel") { done ->
                    Text(
                        text = if (done) "Copied" else copyLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 15.sp)
                    )
                }
            }
        }
        PressableSurface(
            onClick = onShare,
            color = scheme.surfaceContainerLowest,
            contentColor = scheme.primary,
            restingCorner = 18,
            modifier = Modifier.size(56.dp)
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = "Share clean link",
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** A surface that squishes and squares off a little while pressed. */
@Composable
private fun PressableSurface(
    onClick: () -> Unit,
    color: Color,
    contentColor: Color,
    restingCorner: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "pressScale")
    val corner by animateDpAsState(if (pressed) 16.dp else restingCorner.dp, motion.fastSpatialSpec(), label = "pressCorner")
    Surface(
        onClick = onClick,
        color = color,
        contentColor = contentColor,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        content()
    }
}
