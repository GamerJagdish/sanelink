package com.sanelink.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * One text size for texts that should match, such as two tiles' titles side by side: each
 * finds the largest size between [min] and [max] it fits at, and all of them are drawn at the
 * smallest of those. When one has to shrink the others shrink with it, and they grow back
 * together.
 *
 * Each text measures itself while it's laid out ([SharedFitText]) rather than with Text's own
 * auto size, which keeps its result until the text itself changes and so never hears that
 * another text shrank.
 */
@Stable
class SharedTextSize(val min: TextUnit, val max: TextUnit, val step: TextUnit = 1.sp) {

    /** Each text's own fit, in sp. Read while laying out, so a change lays the others out again. */
    private val fits = mutableStateMapOf<Any, Float>()

    internal val shared: Float? get() = fits.values.minOrNull()

    internal fun report(key: Any, size: Float) {
        if (fits[key] != size) fits[key] = size
    }

    internal fun forget(key: Any) {
        fits.remove(key)
    }
}

/** A [SharedTextSize] kept for the life of the caller; a new one when the bounds change. */
@Composable
fun rememberSharedTextSize(min: TextUnit, max: TextUnit): SharedTextSize = remember(min, max) { SharedTextSize(min, max) }

/**
 * [text] on at most [maxLines] lines (break them with "\n"; nothing wraps), at the size the
 * [group] shares: no larger than every member can fit. [key] names this text in the group.
 * It draws itself, so give it semantics through [modifier] if it needs any.
 */
@Composable
fun SharedFitText(
    text: String,
    style: TextStyle,
    group: SharedTextSize,
    key: Any,
    color: ColorProducer,
    maxLines: Int,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    var drawn by remember { mutableStateOf<TextLayoutResult?>(null) }
    DisposableEffect(group, key) { onDispose { group.forget(key) } }
    val policy = remember(text, style, group, key, maxLines, measurer) {
        SharedFitPolicy(text, style, group, key, maxLines, measurer) { drawn = it }
    }
    Layout(
        modifier = modifier.drawBehind { drawn?.let { drawText(it, color = color()) } },
        measurePolicy = policy
    )
}

private class SharedFitPolicy(
    private val text: String,
    private val style: TextStyle,
    private val group: SharedTextSize,
    private val key: Any,
    private val maxLines: Int,
    private val measurer: TextMeasurer,
    private val onLaidOut: (TextLayoutResult) -> Unit
) : MeasurePolicy {

    private fun layoutAt(size: Float, maxWidth: Int = Constraints.Infinity): TextLayoutResult =
        measurer.measure(
            text,
            style.copy(fontSize = size.sp),
            softWrap = false,
            maxLines = maxLines,
            constraints = Constraints(maxWidth = maxWidth)
        )

    /** The largest size this text alone fits [width] at. */
    private fun ownFit(width: Int): Float {
        if (width == Constraints.Infinity) return group.max.value
        var size = group.max.value
        while (size > group.min.value && layoutAt(size).size.width > width) size -= group.step.value
        return size.coerceAtLeast(group.min.value)
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val own = ownFit(constraints.maxWidth)
        group.report(key, own)
        // Read here, so another member shrinking lays this one out again
        val size = minOf(own, group.shared ?: own)
        val result = layoutAt(size, constraints.maxWidth)
        onLaidOut(result)
        return layout(
            result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth),
            result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
        ) {}
    }

    // Asked by rows that size to their content: answered at the size it would use, and without
    // reporting a fit (a question isn't the real width)
    private fun sizeFor(width: Int): Float = minOf(ownFit(width), group.shared ?: group.max.value)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        layoutAt(sizeFor(width)).size.height

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        layoutAt(sizeFor(width)).size.height

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        layoutAt(group.min.value).size.width

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        layoutAt(group.max.value).size.width
}
