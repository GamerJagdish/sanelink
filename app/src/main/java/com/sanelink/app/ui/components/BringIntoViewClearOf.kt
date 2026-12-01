package com.sanelink.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec

/**
 * [base], for a scroller whose bottom [barPx] sits under a bar (a page's Save or Close bar) and
 * whose top [topPx] is the faded gap under the header: what it brings into view, such as a
 * focused text field, stops between the two instead of behind the bar or in the fade. Provide
 * it to the scroller only, and the usual spec again to its content, so the content's own
 * scrollers (a long text field's line) keep their normal behavior.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun bringIntoViewClearOf(base: BringIntoViewSpec, barPx: Float, topPx: Float = 0f): BringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        base.calculateScrollDistance(offset - topPx, size, (containerSize - barPx - topPx).coerceAtLeast(0f))
}
