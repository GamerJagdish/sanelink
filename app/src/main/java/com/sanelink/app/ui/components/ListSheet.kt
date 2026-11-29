package com.sanelink.app.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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
