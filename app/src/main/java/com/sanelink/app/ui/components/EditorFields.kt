package com.sanelink.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.min

/*
 * The custom rule editor's building blocks: labelled field rows on the rule sheet (the same
 * segments as the Rules tab's rows, no outlined boxes), the big site well in the rule card, the
 * sheet's section heads and the badge that grows from a flower into a site's monogram.
 */

/** A focused row's seams round off this far, so the row reads as lifted. */
private val FocusedSeam = 20.dp
private val FieldBorder = 2.dp
private val WellCorner = 28.dp

@Composable
private fun fieldBorderColor(focused: Boolean, isError: Boolean): State<Color> {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    // Never red (that's for destructive confirmations): a field in error keeps a neutral outline
    return animateColorAsState(
        when {
            focused -> scheme.primary
            isError -> scheme.outline
            else -> Color.Transparent
        },
        motion.defaultColorEffects,
        label = "fieldBorder"
    )
}

/**
 * A rounded segment filled with [fill] and outlined in [border] (2dp, inside the edge). Corners
 * and border are read while drawing, so focus changes never recompose what's inside.
 */
private fun Modifier.segment(top: () -> Dp, bottom: () -> Dp, fill: Color, border: () -> Color): Modifier =
    graphicsLayer {
        shape = RoundedCornerShape(top(), top(), bottom(), bottom())
        clip = true
    }.drawWithContent {
        drawRect(fill)
        drawContent()
        val color = border()
        if (color.alpha > 0f) {
            val outline = RoundedCornerShape(top(), top(), bottom(), bottom()).createOutline(size, layoutDirection, this)
            // Half the stroke falls outside the clip, leaving 2dp inside the edge
            drawOutline(outline, color, style = Stroke(width = 2 * FieldBorder.toPx()))
        }
    }

/** Focuses a field when its row is tapped anywhere, without making the row a TalkBack node of its own. */
private fun Modifier.tapToFocus(onTap: State<(() -> Unit)?>): Modifier =
    pointerInput(Unit) { detectTapGestures { onTap.value?.invoke() } }

/**
 * One row of a group on the rule sheet: surfaceBright, 28dp at the group's ends and 6dp at the
 * seams. Focused, its seams round to 20dp and it gets a primary border (a neutral one while
 * [isError] and not focused).
 * A tap anywhere runs [onTap] (focus its field); null for rows that hold no field.
 */
@Composable
internal fun EditorRow(
    index: Int,
    count: Int,
    focused: Boolean,
    isError: Boolean,
    compact: Boolean,
    onTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    trailingGap: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val seam = if (focused) FocusedSeam else RowInnerCorner
    val top = animateDpAsState(if (index == 0) RowOuterCorner else seam, motion.fastSpatialSpec(), label = "editorRowTop")
    val bottom = animateDpAsState(if (index == count - 1) RowOuterCorner else seam, motion.fastSpatialSpec(), label = "editorRowBottom")
    val border = fieldBorderColor(focused, isError)
    val tap = rememberUpdatedState(onTap)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .segment({ top.value }, { bottom.value }, scheme.surfaceBright, { border.value })
            .heightIn(min = if (compact) 64.dp else 72.dp)
            .then(if (onTap != null) Modifier.tapToFocus(tap) else Modifier)
            .padding(contentPadding ?: PaddingValues(horizontal = if (compact) 12.dp else 16.dp, vertical = 12.dp))
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        }
        Column(Modifier.weight(1f), content = content)
        if (trailing != null) {
            Spacer(Modifier.width(trailingGap))
            trailing()
        }
    }
}

/** The second row of a group, under its field row: what the field leads to, while there's anything to show. */
@Composable
internal fun EditorDetailRow(
    visible: Boolean,
    compact: Boolean,
    contentPadding: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = motion.expandIn(reducedMotion),
        exit = motion.collapseOut(reducedMotion)
    ) {
        EditorRow(
            index = 1,
            count = 2,
            focused = false,
            isError = false,
            compact = compact,
            onTap = null,
            contentPadding = contentPadding,
            modifier = Modifier.padding(top = 3.dp),
            content = content
        )
    }
}

/** What's typed into a field, in the code font at [base]'s size. */
@Composable
internal fun codeStyle(base: TextStyle): TextStyle =
    base.copy(fontFamily = GoogleSansCode, color = MaterialTheme.colorScheme.onSurface)

/**
 * The row being built, at hero size, inside the rule card: a surfaceContainerLowest well (so every
 * monogram tone shows on it) with a badge and a field, outlined while focused or in error.
 */
@Composable
internal fun EditorWell(
    focused: Boolean,
    isError: Boolean,
    compact: Boolean,
    onTap: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val border = fieldBorderColor(focused, isError)
    val tap = rememberUpdatedState<(() -> Unit)?>(onTap)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .segment({ WellCorner }, { WellCorner }, scheme.surfaceContainerLowest, { border.value })
            .heightIn(min = if (compact) 72.dp else 88.dp)
            .tapToFocus(tap)
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
    ) {
        leading()
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Column(Modifier.weight(1f), content = content)
    }
}

/**
 * A field's anatomy: its label (primary while focused), the text field itself (its label is what
 * TalkBack reads, with [error] as its error state), and the error under it, marked by an icon
 * rather than red. Shows the keyboard on focus.
 */
@Composable
internal fun EditorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    focused: Boolean,
    error: String?,
    focusRequester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val keyboardController = LocalSoftwareKeyboardController.current
    val labelColor = animateColorAsState(
        when {
            focused -> scheme.primary
            error != null -> scheme.onSurface
            else -> scheme.onSurfaceVariant
        },
        motion.defaultColorEffects,
        label = "fieldLabel"
    )
    Column(modifier) {
        BasicText(
            text = label,
            style = labelStyle,
            color = { labelColor.value },
            modifier = Modifier.clearAndSetSemantics { }
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else maxLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    onFocus(it.isFocused)
                    if (it.isFocused) keyboardController?.show()
                }
                .semantics {
                    contentDescription = label
                    if (error != null) error(error)
                },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                            maxLines = if (singleLine) 1 else maxLines,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                    inner()
                }
            }
        )
        val shownError = rememberExitingValue(error)
        AnimatedVisibility(
            visible = error != null,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            // Marked by an icon rather than a color; already read out as the field's error state
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clearAndSetSemantics { }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_info),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = shownError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface
                )
            }
        }
    }
}

/** A heading on the rule sheet, in the Rules tab's letter-head type: capped at 1.3x, wraps freely. */
@Composable
internal fun SectionHead(text: String, first: Boolean, gutter: Dp, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = DisplayFont,
            fontWeight = FontWeight(900),
            fontSize = cappedSp(22f),
            lineHeight = 1.15.em,
            letterSpacing = (-0.5).sp
        ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = gutter + 8.dp, end = gutter, top = if (first) 4.dp else 24.dp, bottom = 10.dp)
            .semantics { heading() }
    )
}

/**
 * [key], once it has stayed the same for a moment: a badge keyed by what's being typed morphs
 * once the typing pauses, not on every letter. Starts settled, so an opened rule shows its
 * monogram straight away.
 */
@Composable
internal fun rememberSettledKey(key: String?): State<String?> {
    val settled = remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (settled.value == key) return@LaunchedEffect
        delay(350)
        settled.value = key
    }
    return settled
}

/**
 * A badge that is the Custom tab's empty flower while there's no site, and morphs into the site's
 * own monogram (shape, tone and letter, exactly as [DomainMonogram] draws it) once [settled] (see
 * [rememberSettledKey]) names one. [pop] scales the shape, read while drawing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MorphingMonogram(settled: String?, size: Dp, modifier: Modifier = Modifier, pop: () -> Float = { 1f }) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val tone = settled?.let { monogramTone(it) } ?: (scheme.secondaryContainer to scheme.onSecondaryContainer)
    val fill by animateColorAsState(tone.first, motion.defaultColorEffects, label = "monogramFill")
    val onFill = animateColorAsState(tone.second, motion.defaultColorEffects, label = "monogramContent")
    MorphingShape(
        shape = settled?.let(::monogramPolygon) ?: MaterialShapes.Flower,
        color = fill,
        turnDegrees = 60f,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pop()
                scaleY = pop()
            }
            .clearAndSetSemantics { }
    ) {
        AnimatedContent(
            targetState = settled?.firstOrNull { it.isLetterOrDigit() }?.uppercase(),
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "monogramLetter"
        ) { letter ->
            if (letter == null) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_fix_high),
                    contentDescription = null,
                    tint = onFill.value,
                    modifier = Modifier.size(size * 0.45f)
                )
            } else {
                BasicText(
                    text = letter,
                    style = TextStyle(fontFamily = MonogramFont, fontWeight = FontWeight(900), fontSize = (size.value * 0.42f).sp),
                    color = { onFill.value }
                )
            }
        }
    }
}
