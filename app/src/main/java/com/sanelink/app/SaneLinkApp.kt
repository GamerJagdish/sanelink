package com.sanelink.app

import com.sanelink.app.shizuku.ShizukuAutoClean
import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.PowerManager
import com.sanelink.app.data.preferences.AppPreferences
import com.sanelink.app.data.repository.RuleRepository
import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.service.LogModeHost
import com.sanelink.app.shizuku.ShizukuManager

class SaneLinkApp : Application() {

    lateinit var preferences: AppPreferences
        private set

    lateinit var repository: RuleRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferences = AppPreferences(this)
        repository = RuleRepository(this, preferences)
        registerActivityLifecycleCallbacks(ForegroundTracker)
        ShizukuManager.init(this)
        // With Shizuku, its shell process cleans copies itself: no accessibility service needed
        ShizukuAutoClean.start(this)
        // Runs the device-log watcher that stands in for the accessibility service when that's off
        LogModeHost.onAppCreate(this)
    }

    /**
     * Tells [ClipboardMonitor] when the main UI is on screen. Android 13+ only grants log
     * access (with a one-time prompt) to apps in the foreground, so the logcat stream is
     * (re)started from here.
     */
    private object ForegroundTracker : ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            if (activity !is MainActivity) return
            // (Re)start the watcher first, so it can ask for log access while SaneLink is open
            LogModeHost.sync(activity)
            ClipboardMonitor.onAppForeground(activity)
        }

        override fun onActivityPaused(activity: Activity) {
            if (activity is MainActivity) ClipboardMonitor.onAppBackground()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            // Every start of it is logged by the system: a chance to check logs still flow. Not
            // when it's only recreated (rotation, dark mode): nothing is logged for that
            if (activity is MainActivity && savedInstanceState == null) ClipboardMonitor.onAppLaunched()
        }
        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) {
            // The screen turning off stops it too, but then it's still there when it turns on
            if (activity.getSystemService(PowerManager::class.java)?.isInteractive != false) ShizukuManager.grantLogsWhenAway()
        }

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    companion object {
        lateinit var instance: SaneLinkApp
            private set
    }
}
