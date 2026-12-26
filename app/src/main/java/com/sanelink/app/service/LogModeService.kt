package com.sanelink.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sanelink.app.MainActivity
import com.sanelink.app.R
import com.sanelink.app.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The stand-in for the accessibility service when that's off, or missing as in lite: a
 * foreground service that keeps SaneLink's process alive and hosts [ClipboardMonitor], so
 * device logs can report copies while SaneLink isn't on screen. Its quiet notification says how
 * copies are caught; a second, visible one asks the user to open SaneLink when Android needs
 * device logs allowed again (Android 13+ asks only while the app is on screen, after every
 * restart). [LogModeHost] decides when it runs.
 */
class LogModeService : Service() {

    private var scope: CoroutineScope? = null
    private var shown: Notice? = null
    /** Stopping because Android refused to run it: keep the notice that says so. */
    private var stopping = false

    /** What the notifications say right now. */
    private enum class Notice { SHIZUKU, LOGS, STARTING, OPEN_APP, DECLINED, BLOCKED, SILENT }

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Every start must go foreground again, or Android stops the app
        if (!goForeground(shown ?: Notice.STARTING)) return START_NOT_STICKY
        // Restarted by Android after the accessibility service took over
        if (!LogModeHost.wanted(this, autoEnabled = true)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (scope == null) begin()
        return START_STICKY
    }

    private fun begin() {
        ClipboardMonitor.start(this, ClipboardMonitor.Host.LOG_MODE)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch {
                combine(ClipboardMonitor.status, ShizukuManager.cleaning) { status, cleaning ->
                    when {
                        // Shizuku cleaning, or its watch catching copies for the reader (unless that's blocked)
                        cleaning || (status.shizukuActive && !status.readerBlocked) -> Notice.SHIZUKU
                        status.logAccessDenied -> Notice.DECLINED
                        // Running, but this phone keeps it from working
                        status.readerBlocked -> Notice.BLOCKED
                        status.logsSilent -> Notice.SILENT
                        status.logStreamNeedsAppOpen && !status.logStreamRunning -> Notice.OPEN_APP
                        status.logStreamRunning || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> Notice.LOGS
                        else -> Notice.STARTING
                    }
                }.distinctUntilChanged().collect { show(it) }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        // Only a monitor this service started is stopped here
        if (scope != null) ClipboardMonitor.stop(ClipboardMonitor.Host.LOG_MODE)
        scope?.cancel()
        scope = null
        if (!stopping) getSystemService(NotificationManager::class.java)?.cancel(ATTENTION_ID)
        super.onDestroy()
    }

    /** False when Android refused (a start from the background it doesn't allow): then stop. */
    private fun goForeground(notice: Notice): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, ONGOING_ID, ongoing(notice), type)
        shown = notice
        true
    } catch (e: Exception) {
        // Android 15+ refuses a restart from the background (after the process was killed):
        // say so, since nothing else will until SaneLink is opened
        Log.w(TAG, "Not allowed to run in the foreground right now", e)
        postResumeNotice(this)
        stopping = true
        stopSelf()
        false
    }

    private fun show(notice: Notice) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        shown = notice
        try {
            manager.notify(ONGOING_ID, ongoing(notice))
            when (notice) {
                Notice.OPEN_APP -> manager.notify(
                    ATTENTION_ID,
                    attention(this, OPEN_TITLE, OPEN_TEXT)
                )
                Notice.DECLINED -> manager.notify(
                    ATTENTION_ID,
                    attention(this, "Device logs declined", "In SaneLink, open Auto-Sanitize and tap Ask again to keep cleaning copied links.")
                )
                Notice.BLOCKED -> manager.notify(
                    ATTENTION_ID,
                    attention(
                        this,
                        "Your phone blocked auto-clean",
                        "It keeps SaneLink from reading copies in the background. In SaneLink's App info, allow pop-ups or windows in the background.",
                        appInfo(this)
                    )
                )
                Notice.SILENT -> manager.notify(
                    ATTENTION_ID,
                    attention(
                        this,
                        "Auto-clean stopped noticing copies",
                        "Your phone stopped sharing device logs with SaneLink. Turn Developer options back on, or start Shizuku."
                    )
                )
                else -> manager.cancel(ATTENTION_ID)
            }
        } catch (e: SecurityException) {
            // Notifications not allowed: the service keeps running without them
        }
    }

    private fun ongoing(notice: Notice): Notification {
        val (title, text) = when (notice) {
            Notice.SHIZUKU -> "Cleaning copied links" to "Through Shizuku · device logs take over if it stops"
            Notice.LOGS -> "Cleaning copied links" to "Through device logs"
            Notice.STARTING -> "Auto-clean is starting" to "Getting device logs ready"
            Notice.OPEN_APP -> "Auto-clean is waiting" to "Open SaneLink to allow device logs"
            Notice.DECLINED -> "Auto-clean is waiting" to "Device logs were declined"
            Notice.BLOCKED -> "Auto-clean is blocked" to "Your phone keeps SaneLink from reading copies"
            Notice.SILENT -> "Auto-clean is waiting" to "No device logs are coming in"
        }
        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(this))
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val OPEN_TITLE = "Open SaneLink to keep cleaning"
        private const val OPEN_TEXT = "Android asks you to allow device logs while SaneLink is open."

        private const val TAG = "SaneLinkLogMode"
        private const val ONGOING_ID = 41
        private const val ATTENTION_ID = 42
        private const val CHANNEL_ONGOING = "auto_clean"
        private const val CHANNEL_ATTENTION = "auto_clean_attention"

        /** Starts the service; when Android doesn't allow it from here, asks to open SaneLink. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, LogModeService::class.java))
            } catch (e: Exception) {
                // Android 12+ blocks most starts from the background; it starts next time SaneLink opens
                Log.w(TAG, "Unable to start auto-clean now", e)
                postResumeNotice(context)
            }
        }

        /** "Open SaneLink to keep cleaning", without the service: it's what brings it back. */
        private fun postResumeNotice(context: Context) {
            createChannels(context)
            try {
                context.getSystemService(NotificationManager::class.java)
                    ?.notify(ATTENTION_ID, attention(context, OPEN_TITLE, OPEN_TEXT))
            } catch (_: SecurityException) {
                // Notifications not allowed
            }
        }

        private fun attention(context: Context, title: String, text: String, tap: PendingIntent = openApp(context)): Notification =
            NotificationCompat.Builder(context, CHANNEL_ATTENTION)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

        fun stop(context: Context) {
            context.stopService(Intent(context, LogModeService::class.java))
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        /** SaneLink's App info, where phones keep their own background pop-up switch. */
        private fun appInfo(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        private fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ONGOING, context.getString(R.string.log_mode_channel), NotificationManager.IMPORTANCE_MIN).apply {
                    description = context.getString(R.string.log_mode_channel_description)
                    setShowBadge(false)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ATTENTION,
                    context.getString(R.string.log_mode_attention_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.log_mode_attention_channel_description)
                }
            )
        }
    }
}
