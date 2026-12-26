package com.sanelink.app.edition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import com.sanelink.app.BuildConfig

/**
 * Which build this is. Both come from one codebase (Gradle flavors): full has the accessibility
 * service, lite has none, so Play Protect and banking apps that object to one leave it alone.
 * That is the only difference: both catch copies with Shizuku, or with device logs while
 * [com.sanelink.app.service.LogModeService] keeps SaneLink running.
 */
object Edition {
    /** The lite build: no accessibility service anywhere in the app. */
    val lite: Boolean get() = !BuildConfig.ACCESSIBILITY
}

/** Whether the full build's accessibility service is turned on (never, in lite). */
object AccessibilityAccess {

    /** By name: lite doesn't have the class. */
    private const val SERVICE_CLASS = "com.sanelink.app.service.ClipboardAccessibilityService"

    fun enabled(context: Context): Boolean {
        if (Edition.lite) return false
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val enabledByManager = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any {
                it.resolveInfo.serviceInfo.packageName == context.packageName &&
                    it.resolveInfo.serviceInfo.name == SERVICE_CLASS
            } == true
        if (enabledByManager) return true

        val expected = "${context.packageName}/$SERVICE_CLASS"
        val enabledString = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledString.split(":").any { it.equals(expected, ignoreCase = true) }
    }
}

/**
 * Copy detection without Shizuku or the accessibility service: device logs (READ_LOGS) say a copy happened, and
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

    /**
     * Everything cleaning without the accessibility service needs is granted. Below Android 10
     * that's nothing, but only lite cleans that way there: full has its service for it.
     */
    fun ready(context: Context): Boolean =
        if (needsSignal) logsGranted(context) && overlayGranted(context) else Edition.lite
}
