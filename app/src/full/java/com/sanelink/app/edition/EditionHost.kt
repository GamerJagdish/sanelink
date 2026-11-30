package com.sanelink.app.edition

import android.app.NotificationManager
import android.content.Context
import com.sanelink.app.SaneLinkApp

/**
 * Full build: the accessibility service hosts the clipboard monitor, and Android starts and
 * stops it as the user turns it on or off, so there is nothing to run here.
 */
object EditionHost {

    fun onAppCreate(app: SaneLinkApp) {
        // Installed over lite: its notification channels would linger in this app's settings
        app.getSystemService(NotificationManager::class.java)?.let { manager ->
            LITE_CHANNELS.forEach(manager::deleteNotificationChannel)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun sync(context: Context) = Unit

    private val LITE_CHANNELS = listOf("auto_clean", "auto_clean_attention")
}
