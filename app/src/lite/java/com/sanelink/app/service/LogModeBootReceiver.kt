package com.sanelink.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.edition.LogModeAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * After a reboot or an update, starts [LogModeService] again when it ran before. Below Android
 * 13 cleaning then simply goes on; on 13+ Android asks to allow device logs once SaneLink is on
 * screen, so the service posts a notice that says to open it.
 */
class LogModeBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                val enabled = SaneLinkApp.instance.preferences.autoSanitizeEnabled.first()
                if (enabled && LogModeAccess.ready(context)) LogModeService.start(context)
            } finally {
                pending.finish()
            }
        }
    }
}
