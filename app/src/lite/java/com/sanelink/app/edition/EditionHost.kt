package com.sanelink.app.edition

import android.content.Context
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.service.LogModeService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Lite build: with no accessibility service, [LogModeService] hosts the clipboard monitor. It
 * runs while Auto-Sanitize is on and device-log cleaning has what it needs, so cleaning goes
 * on (or asks to be resumed) as soon as Shizuku stops, instead of only after SaneLink is opened.
 */
object EditionHost {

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

    /**
     * Starts or stops the service to match the switch and the grants. Call it when either may
     * have changed: SaneLink coming on screen, a grant made through Shizuku, after a reboot.
     */
    fun sync(context: Context) {
        val enabled = autoEnabled ?: return
        if (enabled && LogModeAccess.ready(context)) LogModeService.start(context) else LogModeService.stop(context)
    }
}
