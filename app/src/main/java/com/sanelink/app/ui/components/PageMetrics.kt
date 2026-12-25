package com.sanelink.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

/** The space between a page's content and the screen's sides. */
@Composable
fun rememberPageGutter(): Dp = if (LocalConfiguration.current.screenWidthDp < 340) 16.dp else 20.dp

/** True on narrow screens and with large text, where rows stack instead of sitting side by side. */
@Composable
fun rememberCompact(): Boolean =
    LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.3f

/** [base] grown with [fontScale], but by at most [cap] times. */
internal fun cappedTextSize(base: Float, fontScale: Float, cap: Float): Float =
    base * min(fontScale, cap) / fontScale

/** A display text size: grows with the font scale, but at most 1.3x. */
@Composable
fun cappedSp(base: Float): TextUnit = cappedTextSize(base, LocalDensity.current.fontScale, 1.3f).sp
