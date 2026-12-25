package com.sanelink.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sanelink.app.SaneLinkApp
import kotlinx.coroutines.flow.first

/** Short, subtle "click" vibration used across SaneLink. Silently does nothing if unavailable. */
fun Context.performClickHaptic() = vibrate(firm = false)

/** [performClickHaptic], but only when the user has haptic feedback enabled. */
suspend fun Context.performClickHapticIfEnabled() {
    if (SaneLinkApp.instance.preferences.hapticFeedbackEnabled.first()) performClickHaptic()
}

/**
 * A firmer "done" vibration, for actions finished by holding (copying a recent link with a long
 * press). Silently does nothing if unavailable.
 */
fun Context.performConfirmHaptic() = vibrate(firm = true)

/** [performConfirmHaptic], but only when the user has haptic feedback enabled. */
suspend fun Context.performConfirmHapticIfEnabled() {
    if (SaneLinkApp.instance.preferences.hapticFeedbackEnabled.first()) performConfirmHaptic()
}

private fun Context.vibrate(firm: Boolean) {
    try {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(if (firm) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK)
        } else {
            VibrationEffect.createOneShot(if (firm) 40 else 30, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vibrator?.vibrate(effect)
    } catch (_: Exception) {
        // Vibration is non-critical
    }
}
