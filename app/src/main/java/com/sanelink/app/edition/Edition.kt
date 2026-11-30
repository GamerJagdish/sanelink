package com.sanelink.app.edition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.sanelink.app.BuildConfig

/**
 * Which build this is. Both come from one codebase (Gradle flavors): full has the accessibility
 * service, lite has none, so Play Protect and banking apps that object to one leave it alone.
 * Lite catches copies with Shizuku, or with device logs while [EditionHost] keeps it running.
 */
object Edition {
    /** The lite build: no accessibility service anywhere in the app. */
    val lite: Boolean get() = !BuildConfig.ACCESSIBILITY
}

/**
 * Lite's own copy detection without Shizuku: device logs (READ_LOGS) say a copy happened, and
 * "Display over other apps" lets SaneLink open its invisible reader from the background, which
 * Android otherwise blocks without an accessibility service. Below Android 10 apps can read
 * the clipboard in the background, so neither is needed there.
 */
object LogModeAccess {

    /** Android 10+ needs a system signal to notice copies, and focus to read them. */
    val needsSignal: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun logsGranted(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED

    fun overlayGranted(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Android 13+: whether SaneLink may post its "open SaneLink to keep cleaning" notice. */
    fun notificationsGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Everything device-log cleaning needs is granted. */
    fun ready(context: Context): Boolean = !needsSignal || (logsGranted(context) && overlayGranted(context))
}
