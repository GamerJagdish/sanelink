package com.sanelink.app.ui.components.dock

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Set while the dock is leaving, so its content plays its exit before the card goes. */
@Stable
class DockLeaving {
    var value by mutableStateOf(false)
}

val LocalDockLeaving = staticCompositionLocalOf { DockLeaving() }
