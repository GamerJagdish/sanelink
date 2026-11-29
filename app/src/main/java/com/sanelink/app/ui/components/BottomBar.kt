package com.sanelink.app.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Height of the docked navigation bar, gesture area included. Main screens scroll under the
 * bar (it blurs them), so they end their content this far above the bottom.
 */
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

/** Top corners of the docked navigation bar: the same curve family as the dashboard's Recent sheet. */
val BottomBarCorner = 36.dp
