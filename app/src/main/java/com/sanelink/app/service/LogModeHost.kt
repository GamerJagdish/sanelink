package com.sanelink.app.service

import android.content.Context
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.edition.AccessibilityAccess
import com.sanelink.app.edition.LogModeAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Decides when [LogModeService] hosts the clipboard monitor: while Auto-Sanitize is on, the
 * accessibility service is off (always, in lite) and device-log cleaning has what it needs.
 * Cleaning then goes on (or asks to be resumed) as soon as Shizuku stops, instead of only after
 * SaneLink is opened. With the accessibility service on, that one hosts the monitor instead.
 */
object LogModeHost {

    /** By then Android has taken a service that was just turned off out of its list. */
    private const val ACCESSIBILITY_SETTLE_MS = 500L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The dashboard switch; null until DataStore's first read. */
    @Volatile private var autoEnabled: Boolean? = null

    fun onAppCreate(app: SaneLinkApp) {
        scope.launch {
            app.preferences.autoSanitizeEnabled.distinctUntilChanged().collect { enabled ->
                autoEnabled = enabled
                sync(app)
            }
        }
    }

    /** Whether device logs should run without the accessibility service right now. */
    fun wanted(context: Context, autoEnabled: Boolean): Boolean =
        autoEnabled && LogModeAccess.ready(context) && !AccessibilityAccess.enabled(context)

    /**
     * Starts or stops the service to match the switch and the grants. Call it when either may
     * have changed: SaneLink coming on screen, a grant made through Shizuku, after a reboot.
     */
    fun sync(context: Context) {
        val enabled = autoEnabled ?: return
        if (wanted(context, enabled)) LogModeService.start(context) else LogModeService.stop(context)
    }

    /** The accessibility service was turned off: device logs take over when they're set up. */
    fun onAccessibilityStopped(context: Context) {
        val app = context.applicationContext
        scope.launch {
            delay(ACCESSIBILITY_SETTLE_MS)
            sync(app)
        }
    }
}
