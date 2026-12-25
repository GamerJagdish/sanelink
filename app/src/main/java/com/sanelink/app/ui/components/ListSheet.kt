package com.sanelink.app.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Top corners of a raised list sheet: the same curve as the dashboard's Recent sheet. */
val ListSheetCorner = 40.dp

/** Room between a sheet's top edge and its first item; the curve itself runs on past it. */
val ListSheetLead = 16.dp

/**
 * Where a raised sheet starts in this list, in pixels from the list's top: the offset of the
 * item keyed [topKey] (at [topIndex]) that marks the sheet's top edge, worked out even once that
 * item has scrolled away, so the curve never snaps square. Null while the sheet starts below
 * the viewport. Read it only while drawing.
 */
fun LazyListState.sheetTop(topKey: Any, topIndex: Int, leadPx: Float, cornerPx: Float): Float? {
    val visible = layoutInfo.visibleItemsInfo
    val first = visible.firstOrNull() ?: return null
    visible.firstOrNull { it.key == topKey }?.let { return it.offset.toFloat() }
    return when {
        first.index == topIndex + 1 -> first.offset - leadPx
        first.index > topIndex -> -2 * cornerPx
        else -> null
    }
}

/**
 * Paints one raised sheet behind a list, curved top included, from [top] (see [sheetTop]) down:
 * painted once, so it can't crack between items, and read while drawing, so scrolling never
 * recomposes.
 */
fun Modifier.listSheet(top: () -> Float?, color: Color, corner: Dp = ListSheetCorner): Modifier = drawBehind {
    val t = top() ?: return@drawBehind
    if (t >= size.height) return@drawBehind
    val r = corner.toPx()
    // Kept inside the list: a curve that has scrolled above it mustn't paint over what's there
    clipRect {
        drawRoundRect(color, topLeft = Offset(0f, t), size = Size(size.width, 2 * r), cornerRadius = CornerRadius(r))
        val y = maxOf(t + r, 0f)
        if (size.height > y) {
            drawRect(color, topLeft = Offset(0f, y), size = Size(size.width, size.height - y))
        }
    }
}

/**
 * A rule page's scrolling body: content on the page, then one raised sheet behind everything from
 * [sheetTop] down (in pixels of the scrolled content, NaN until it's placed; read while drawing).
 * [innerPadding] is the Scaffold's: the sheet runs on under the bottom bar, so its rounded corners
 * show the sheet, and the content ends with room of its own to scroll clear of it. [headerGap] is
 * empty at rest, and where content scrolling up fades out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SheetPageColumn(
    innerPadding: PaddingValues,
    headerGap: Dp,
    scroll: ScrollState,
    sheetTop: () -> Float,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val overscroll = rememberOverscrollEffect()
    // Bringing a focused field into view keeps it clear of the bar the sheet runs under, not just
    // of the keyboard; the content inside keeps the usual behavior for its own scrollers (text
    // fields, presets)
    val defaultBringIntoView = LocalBringIntoViewSpec.current
    // A little air above the bar too, so the field doesn't sit flush against it
    val barPx = with(density) { (innerPadding.calculateBottomPadding() + 12.dp).toPx() }
    // And below the faded gap under the header
    val gapPx = with(density) { headerGap.toPx() }
    val clearOfBar = remember(defaultBringIntoView, barPx, gapPx) { bringIntoViewClearOf(defaultBringIntoView, barPx, gapPx) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides clearOfBar) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                // The stretch moves the painted sheet with the content, so its curve never steps
                .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                .topScrollFade(scheme.background, height = headerGap)
                // Painted in viewport space (before the scroll), so it always reaches the bar
                .listSheet(top = { sheetTop().takeUnless { it.isNaN() }?.minus(scroll.value) }, color = scheme.surfaceContainerHigh)
                .verticalScroll(scroll, overscrollEffect = overscroll?.withoutVisualEffect())
                .imeNestedScroll()
        ) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoView) { content() }
        }
    }
}
