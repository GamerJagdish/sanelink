package com.sanelink.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.R

/**
 * Height of the navigation bar and the space below it, gesture area included. Main screens
 * scroll under the bar (it blurs them), so they end their content this far above the bottom.
 */
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

/** The little move an icon makes when its screen is selected: each one acts out what it is. */
enum class NavIconMotion {
    /** The broom sweeps: it swings out and wobbles back about its handle. */
    Sweep,
    /** The shield braces: it pops up and rings back to size. */
    Pop,
    /** The gear turns a step. */
    Spin
}

/** One main screen in the navigation bar: an outlined icon at rest, the filled one when selected. */
@Immutable
data class NavDestination(
    val label: String,
    @DrawableRes val icon: Int,
    @DrawableRes val iconSelected: Int,
    val motion: NavIconMotion = NavIconMotion.Pop
)

val MainNavDestinations = listOf(
    NavDestination("Dashboard", R.drawable.ic_cleaning_services, R.drawable.ic_cleaning_services_filled, NavIconMotion.Sweep),
    NavDestination("Rules", R.drawable.ic_shield, R.drawable.ic_shield_filled, NavIconMotion.Pop),
    NavDestination("Settings", R.drawable.ic_settings, R.drawable.ic_settings_filled, NavIconMotion.Spin)
)

/**
 * A navigation label that always stays on one line: when it doesn't fit (narrow screens, large
 * font scales) it shrinks until the whole word does, instead of breaking "Dashboard" mid-word.
 *
 * It measures the text itself rather than using BasicText's auto-size, which didn't shrink a
 * single long word reliably. With [fitTogether] (all the bar's labels) every label takes the size
 * that fits the widest of them, so neighbours never end up different sizes.
 */
@Composable
fun NavLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    fitTogether: List<String> = listOf(text),
    // sp scales with the font scale: at 2.0 this is still 12dp of text
    minFontSize: androidx.compose.ui.unit.TextUnit = 6.sp
) {
    val color = LocalContentColor.current
    val measurer = rememberTextMeasurer()
    val base = style.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
    Spacer(
        modifier
            .semantics { this.text = AnnotatedString(text) }
            .layout { measurable, constraints ->
                val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
                fun measure(size: Float, t: String) = measurer.measure(
                    t,
                    base.copy(
                        fontSize = size.sp,
                        letterSpacing = if (base.letterSpacing.isSp && base.fontSize.isSp) {
                            (base.letterSpacing.value * size / base.fontSize.value).sp
                        } else base.letterSpacing
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                fun widest(size: Float) = fitTogether.maxOf { measure(size, it).size.width }
                var size = base.fontSize.value
                var width = widest(size)
                if (width > maxWidth) {
                    // Straight to about the right size, then down in half steps until it fits
                    size = (size * maxWidth / width).coerceAtLeast(minFontSize.value)
                    size = (kotlin.math.floor(size * 2f) / 2f).coerceAtLeast(minFontSize.value)
                    width = widest(size)
                    while (width > maxWidth && size > minFontSize.value) {
                        size -= 0.5f
                        width = widest(size)
                    }
                }
                val result = measure(size, text)
                layoutResult.value = result
                val w = result.size.width.coerceAtMost(maxWidth).coerceAtLeast(constraints.minWidth)
                val h = result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                // The drawing below hangs off the inner node, so it is measured and placed at this size
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }
            .drawBehind {
                val result = layoutResult.value ?: return@drawBehind
                drawText(result, color = color, topLeft = Offset((size.width - result.size.width) / 2f, 0f))
            }
    )
}
