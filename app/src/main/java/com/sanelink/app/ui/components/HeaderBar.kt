package com.sanelink.app.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sizes for a page's top app bar, so the space under its title belongs to the page instead of
 * the bar: the bar ends [Shift] sooner than M3's 64dp, with its title (and icons) exactly where
 * a 64dp bar centers them, and the page adds [Shift] to the top of its own content. At rest
 * nothing moves; once the page scrolls, that space fades the content out ([topScrollFade])
 * instead of the bar cutting it off.
 */
object HeaderBar {
    val Shift = 8.dp

    /** Pass as the bar's `expandedHeight`. */
    val Height = 64.dp - Shift * 2

    /** Pass as the bar's `windowInsets`. */
    @OptIn(ExperimentalMaterial3Api::class)
    val windowInsets: WindowInsets
        @Composable get() = TopAppBarDefaults.windowInsets.add(WindowInsets(top = Shift))
}

/**
 * Turns the empty gap at the top of a scrolling area into a fade, in the color of what's above
 * it: content scrolling up fades out across the gap instead of being cut off at a hard edge. The
 * content's own top gap should be at least [height], so at rest nothing is under the fade and
 * the page looks untouched; only content that has scrolled into the gap fades.
 *
 * Put it before the scroll modifier, so it's drawn over the viewport rather than scrolling with it.
 */
fun Modifier.topScrollFade(color: Color, height: Dp): Modifier = drawWithContent {
    drawContent()
    val fadePx = height.toPx()
    drawRect(
        brush = Brush.verticalGradient(0f to color, 1f to color.copy(alpha = 0f), startY = 0f, endY = fadePx),
        size = Size(size.width, fadePx)
    )
}
