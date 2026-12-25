package com.sanelink.app.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Opens the first of [intents] this phone has an app or a system screen for (some OEM builds lack
 * one, some phones have no browser). False when none opened.
 */
fun Context.openFirst(vararg intents: Intent): Boolean = intents.any { intent ->
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }
}

/** Opens [url] in the browser. False on a phone without one. */
fun Context.openWeb(url: String): Boolean = openFirst(Intent(Intent.ACTION_VIEW, url.toUri()))
