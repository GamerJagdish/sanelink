package com.sanelink.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.sanelink.app.edition.LogModeAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reads the clipboard through a 1x1 transparent overlay window instead of an activity.
 *
 * Android 10+ lets an app read the clipboard while one of its windows has focus. Lite has no
 * accessibility service, so opening [ClipboardReaderActivity] from the background rests on
 * "Display over other apps" alone, and some phones (OnePlus, OPPO, Xiaomi) block background
 * activity starts with a setting of their own anyway. A focusable overlay window needs nothing
 * but "Display over other apps", so it's tried first. Like the activity, it takes focus for a
 * moment, cleans the clipboard and goes away; it draws nothing and lets touches through.
 */
object OverlayClipboardReader {

    private const val TAG = "SaneLinkOverlayRead"
    private const val FOCUS_TIMEOUT_MS = 1_200L

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var shown: View? = null

    /**
     * Shows the window and cleans the clipboard once it has focus. [onDone] gets true when it
     * read the clipboard, false when the window couldn't be shown or never got focus. Returns
     * false right away (without calling [onDone]) when overlays aren't allowed.
     */
    fun read(context: Context, onDone: (Boolean) -> Unit): Boolean {
        val ctx = context.applicationContext
        if (!LogModeAccess.overlayGranted(ctx) || shown != null) return false
        val wm = ctx.getSystemService(WindowManager::class.java) ?: return false

        var finished = false
        lateinit var view: View
        fun finish(read: Boolean) {
            if (finished) return
            finished = true
            main.removeCallbacksAndMessages(view)
            try {
                wm.removeView(view)
            } catch (_: Exception) {
                // Already gone
            }
            if (shown === view) shown = null
            onDone(read)
        }
        view = object : View(ctx) {
            override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                super.onWindowFocusChanged(hasWindowFocus)
                if (!hasWindowFocus || finished) return
                // Focus came: a slow read (rules still loading) must not count as "no focus"
                main.removeCallbacksAndMessages(view)
                scope.launch {
                    try {
                        ClipboardCleaner.cleanPrimaryClip(ctx)
                    } finally {
                        finish(true)
                    }
                }
            }
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Focusable (no FLAG_NOT_FOCUSABLE) but never touched, and nothing to draw
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSPARENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "SaneLink clipboard reader"
            windowAnimations = 0
        }
        return try {
            wm.addView(view, params)
            shown = view
            main.postAtTime({ finish(false) }, view, android.os.SystemClock.uptimeMillis() + FOCUS_TIMEOUT_MS)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to show the overlay reader", e)
            false
        }
    }
}
