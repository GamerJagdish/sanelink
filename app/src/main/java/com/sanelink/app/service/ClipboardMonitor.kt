package com.sanelink.app.service

import com.sanelink.app.edition.LogModeAccess
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import android.os.SystemClock
import com.sanelink.app.SaneLinkApp
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.sanelink.app.core.clipboard.ClipboardLogParser
import com.sanelink.app.core.clipboard.ClipboardLoopGuard
import com.sanelink.app.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Background clipboard watcher. The accessibility service hosts it when that's on (its binding
 * keeps our process alive and exempts us from Android's background-activity-start limits).
 * When it's off, or missing as in lite, [LogModeService] hosts it, and "Display over other
 * apps" provides the exemption.
 *
 * Change signals, in order of reliability:
 * 1. **Clipboard listener** – delivered directly on Android 8–9 (and whenever SaneLink is
 *    focused). We clean in-process, no UI needed.
 * 2. **Logcat denial line** (Android 10+) – every clipboard change makes the system log
 *    "Denying clipboard access to <our package>". Catches every copy in every app. Read either
 *    through Shizuku (shell privileges, no prompts) or our own logcat with `READ_LOGS` via ADB.
 * 3. **Accessibility copy heuristics** – "Copy"/"Copy link" clicks, "Copied" toasts and the
 *    Android 13+ clipboard overlay. Works without ADB but only for recognisable copy UIs.
 *
 * Signals 2 and 3 open [ClipboardReaderActivity] for a split second: Android 10+ only lets the
 * focused app read the clipboard.
 */
object ClipboardMonitor {

    private const val TAG = "SaneLinkClipboard"
    private const val LOGCAT_RESTART_DELAY_MS = 5_000L
    /** How long to let an installed Shizuku connect before falling back to our own log reader. */
    private const val SHIZUKU_GRACE_MS = 5_000L
    /** After the log-access prompt closes, how long to wait for proof of access before calling it declined. */
    private const val CONSENT_CHECK_MS = 4_000L
    private const val PROBE_LOOKBACK_MS = 5_000L
    /** After SaneLink opens, how long the system's launch lines have to reach the log reader. */
    private const val LIVENESS_CHECK_MS = 6_000L
    /** How long the reader may take to get focus before it counts as blocked. */
    private const val READER_FOCUS_TIMEOUT_MS = 2_000L

    /** What keeps the monitor running. */
    enum class Host { ACCESSIBILITY, LOG_MODE }

    data class Status(
        val serviceConnected: Boolean = false,
        /** `READ_LOGS` granted via ADB. */
        val logAccessGranted: Boolean = false,
        /** A logcat stream is currently running. */
        val logStreamRunning: Boolean = false,
        /** Shizuku's shell service is streaming clipboard signals (preferred over our own logcat). */
        val shizukuActive: Boolean = false,
        /**
         * Detection is proven to work: a system clipboard signal arrived (logcat or Shizuku), or
         * our log reader saw another process's lines, which Android only allows once access is granted.
         */
        val logStreamVerified: Boolean = false,
        /** Android 13+: the user declined the "access all device logs" prompt. */
        val logAccessDenied: Boolean = false,
        /** Android 13+: the stream must be (re)started while SaneLink is open. */
        val logStreamNeedsAppOpen: Boolean = false,
        /**
         * The log reader runs but no other process's lines reach it any more (seen when SaneLink
         * opened and the system's own launch lines never arrived). Some phones stop sharing
         * device logs, e.g. when Developer options is turned off.
         */
        val logsSilent: Boolean = false,
        /**
         * A copy was noticed but SaneLink couldn't get focus to read it: the phone blocked its
         * reader from opening in the background (an OEM "background pop-ups" setting).
         */
        val readerBlocked: Boolean = false
    )

    val guard = ClipboardLoopGuard()

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var scope: CoroutineScope? = null
    private var appContext: Context? = null
    private var host: Host? = null
    private var clipboardManager: ClipboardManager? = null
    private var logcatProcess: Process? = null
    @Volatile private var isAppInForeground = false
    /** Mirrors the dashboard toggle, so paused protection never steals focus. */
    @Volatile private var autoSanitizeEnabled = true
    private var shizukuGraceUntil = 0L
    /** Android 13+: our log reader is running but access hasn't been confirmed yet. */
    @Volatile private var awaitingLogConsent = false
    private val consentCheck = Runnable { checkLogConsent() }
    /** When the log reader last saw another process's line (uptime ms); proof logs still flow. */
    @Volatile private var lastForeignLineAt = 0L
    private var launchedAt = 0L
    /** When the running log reader was started (uptime ms). */
    private var logReaderStartedAt = 0L
    private val livenessCheck = Runnable { checkLiveness() }
    /** When the reader activity was last opened for a copy and hasn't had focus since; 0 if none. */
    private var readerOpenedAt = 0L
    private val readerCheck = Runnable { checkReader() }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val ctx = appContext ?: return@OnPrimaryClipChangedListener
        // Shizuku's shell process is cleaning copies itself: don't clean them twice
        if (ShizukuManager.cleaning.value) return@OnPrimaryClipChangedListener
        // Only delivered when we are allowed to read (pre-Android 10, or SaneLink focused).
        // Skip our own writes (copy buttons, cleaned links) without reading them: a read
        // makes Android show "SaneLink pasted from your clipboard" for nothing.
        val cm = clipboardManager
        if (guard.isInEchoWindow() || (cm != null && ClipboardCleaner.holdsOwnClip(cm))) {
            return@OnPrimaryClipChangedListener
        }
        scope?.launch { ClipboardCleaner.cleanPrimaryClip(ctx) }
    }

    /** Called by the [host] service when it starts. It takes over from the other one. */
    fun start(context: Context, host: Host) {
        val ctx = context.applicationContext
        this.host?.let(::stop)
        this.host = host
        appContext = ctx
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main).also { s ->
            s.launch {
                SaneLinkApp.instance.preferences.autoSanitizeEnabled.collect { autoSanitizeEnabled = it }
            }
            // New rules: a link copied again should be cleaned with them, not skipped as seen
            s.launch {
                val repository = SaneLinkApp.instance.repository
                // Only on a real rule change, not on every settings or stats write
                combine(repository.clearUrlsData, repository.customRules, repository.disabledProviderIds) { rules, customs, off ->
                    Triple(rules, customs, off)
                }.distinctUntilChanged().collect { guard.resetSeen() }
            }
            // Shizuku stopped cleaning (stopped, or debugging turned off): our log reader takes over
            s.launch {
                ShizukuManager.cleaning.collect { cleaning -> if (!cleaning) maybeStartLogStream() }
            }
        }
        clipboardManager = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.also {
            it.addPrimaryClipChangedListener(clipListener)
        }
        _status.update { it.copy(serviceConnected = true) }
        shizukuGraceUntil = SystemClock.uptimeMillis() + SHIZUKU_GRACE_MS
        refreshPermissionState(ctx)
        ShizukuManager.startWatching(
            onClipboardSignal = ::onSystemClipboardSignal,
            onActive = { active ->
                // Shizuku replacing the reader also means there is nothing to open SaneLink for
                _status.update { it.copy(shizukuActive = active, logStreamNeedsAppOpen = if (active) false else it.logStreamNeedsAppOpen) }
                // Shizuku replaces our own logcat stream; fall back to it if Shizuku goes away.
                if (active) stopLogStream() else maybeStartLogStream()
            }
        )
        maybeStartLogStream()
    }

    /** Called when the [host] service is unbound or destroyed; ignored once the other one took over. */
    fun stop(host: Host) {
        if (this.host != host) return
        this.host = null
        ShizukuManager.stopWatching()
        // Drop pending focused reads and logcat restarts scheduled while the service ran
        mainHandler.removeCallbacksAndMessages(null)
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        clipboardManager = null
        stopLogStream()
        scope?.cancel()
        scope = null
        appContext = null
        readerOpenedAt = 0L
        _status.update {
            it.copy(serviceConnected = false, logStreamRunning = false, shizukuActive = false, logStreamNeedsAppOpen = false, logsSilent = false)
        }
    }

    /** SaneLink UI came to the foreground: good moment to (re)start the logcat stream. */
    fun onAppForeground(context: Context) {
        isAppInForeground = true
        refreshPermissionState(context.applicationContext)
        maybeStartLogStream()
        // Back from the log-access prompt (or opened while it's pending): check the answer shortly
        if (awaitingLogConsent) {
            mainHandler.removeCallbacks(consentCheck)
            mainHandler.postDelayed(consentCheck, CONSENT_CHECK_MS)
        }
    }

    /** "Ask again" after the log-access prompt was declined. Call while SaneLink is on screen. */
    fun retryLogAccess() {
        _status.update { it.copy(logAccessDenied = false) }
        stopLogStream()
        maybeStartLogStream()
    }

    /**
     * Android doesn't report the prompt's answer. If the stream has seen nothing from other
     * processes a few seconds after SaneLink is back on screen, the user declined: Android then
     * only shows the app its own logs. Stop the useless reader and say so on the setup page.
     */
    private fun checkLogConsent() {
        if (!awaitingLogConsent || !isAppInForeground) return
        if (logcatProcess?.isAliveCompat() != true) return
        awaitingLogConsent = false
        stopLogStream()
        // Earlier proof (say from Shizuku) doesn't cover this reader: after "Ask again" the
        // setup page must wait for the new answer instead of calling it allowed at once
        _status.update { it.copy(logAccessDenied = true, logStreamVerified = false) }
    }

    private fun onLogAccessConfirmed() {
        awaitingLogConsent = false
        mainHandler.removeCallbacks(consentCheck)
        val s = _status.value
        if (!s.logStreamVerified || s.logAccessDenied || s.logsSilent) {
            _status.update { it.copy(logStreamVerified = true, logAccessDenied = false, logsSilent = false) }
        }
    }

    fun onAppBackground() {
        isAppInForeground = false
    }

    /**
     * SaneLink's main screen was just started: the system logs that start under
     * [ClipboardLogParser.PROBE_TAG], so a running log reader should see another process's line
     * within moments. If none arrives, logs no longer reach SaneLink (some phones stop sharing
     * them, e.g. when Developer options is turned off) and cleaning can't notice copies.
     */
    fun onAppLaunched() {
        launchedAt = SystemClock.uptimeMillis()
        mainHandler.removeCallbacks(livenessCheck)
        mainHandler.postDelayed(livenessCheck, LIVENESS_CHECK_MS)
    }

    private fun checkLiveness() {
        // Only a reader that already has access can prove anything; a new one has its own check
        if (logcatProcess?.isAliveCompat() != true || awaitingLogConsent) return
        if (_status.value.shizukuActive || ShizukuManager.cleaning.value) return
        // Started after the screen (say, once Shizuku had its chance): it never saw the launch lines
        if (logReaderStartedAt > launchedAt) return
        // The launch line is logged just before the screen starts, so allow for that
        val silent = lastForeignLineAt < launchedAt - PROBE_LOOKBACK_MS
        if (silent != _status.value.logsSilent) {
            _status.update { it.copy(logsSilent = silent, logStreamVerified = if (silent) false else it.logStreamVerified) }
        }
    }

    /** [ClipboardReaderActivity] got focus: the phone lets SaneLink read copies. */
    fun onReaderFocused() {
        readerOpenedAt = 0L
        mainHandler.removeCallbacks(readerCheck)
        if (_status.value.readerBlocked) _status.update { it.copy(readerBlocked = false) }
    }

    /**
     * The reader was opened for a copy and never got focus. Only counted while the screen is on
     * and unlocked, since a locked phone keeps it from getting focus anyway.
     */
    private fun checkReader() {
        val ctx = appContext ?: return
        if (readerOpenedAt == 0L) return
        readerOpenedAt = 0L
        val power = ctx.getSystemService(android.os.PowerManager::class.java)
        val keyguard = ctx.getSystemService(android.app.KeyguardManager::class.java)
        if (power?.isInteractive != true || keyguard?.isKeyguardLocked == true) return
        if (!_status.value.readerBlocked) _status.update { it.copy(readerBlocked = true) }
    }

    fun refreshPermissionState(context: Context) {
        val granted = context.checkSelfPermission(Manifest.permission.READ_LOGS) ==
            PackageManager.PERMISSION_GRANTED
        _status.update { it.copy(logAccessGranted = granted) }
    }

    /** The system reported a clipboard change for our package (logcat or Shizuku). */
    private fun onSystemClipboardSignal() {
        onLogAccessConfirmed()
        requestFocusedRead()
    }


    /**
     * Something suggests the clipboard just changed. On Android 10+ we need focus to read it,
     * so briefly show the invisible reader.
     */
    fun requestFocusedRead(delayMillis: Long = 0L) {
        val ctx = appContext ?: return
        // Shizuku's shell process reads and cleans copies itself: no focus trick needed
        if (ShizukuManager.cleaning.value) return
        // Paused from the dashboard: don't open the reader (it would take focus for nothing)
        if (!autoSanitizeEnabled) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Background reads are allowed; the listener normally already handled it.
            scope?.launch { ClipboardCleaner.cleanPrimaryClip(ctx) }
            return
        }
        if (isAppInForeground) {
            // We already have focus; the listener receives the change directly.
            return
        }
        // Log mode: without "Display over other apps" (turned off since) the reader can't open from
        // the background; stop the watcher so the app says setup is needed instead of "cleaning"
        if (host == Host.LOG_MODE && !LogModeAccess.overlayGranted(ctx)) {
            LogModeHost.sync(ctx)
            return
        }
        mainHandler.postDelayed({
            if (!guard.tryAcquireFocusedRead()) return@postDelayed
            // Log mode: a focusable overlay window first. It needs only "Display over other apps",
            // which some phones' own "background pop-ups" setting doesn't block
            if (host == Host.LOG_MODE && OverlayClipboardReader.read(ctx) { read -> if (read) onReaderFocused() else openReaderActivity(ctx) }) {
                return@postDelayed
            }
            openReaderActivity(ctx)
        }, delayMillis)
    }

    private fun openReaderActivity(ctx: Context) {
        try {
            ctx.startActivity(ClipboardReaderActivity.createIntent(ctx))
            readerOpenedAt = SystemClock.uptimeMillis()
            mainHandler.removeCallbacks(readerCheck)
            mainHandler.postDelayed(readerCheck, READER_FOCUS_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open clipboard reader", e)
        }
    }

    // ---- Logcat stream (Android 10+) -------------------------------------------------------

    private fun maybeStartLogStream() {
        val ctx = appContext ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return // not needed
        if (_status.value.shizukuActive) return
        // Shizuku's shell process cleans copies itself: our reader would only ask for log access
        if (ShizukuManager.cleaning.value) return
        if (!_status.value.logAccessGranted) return
        // Declined until the user taps "Ask again", so the prompt doesn't reappear on every open
        if (_status.value.logAccessDenied) return
        if (logcatProcess?.isAliveCompat() == true) return

        // Shizuku needs no log-access prompt. If it's installed, give it a moment to connect
        // after start-up instead of racing it and showing Android's prompt for nothing.
        val graceLeft = shizukuGraceUntil - SystemClock.uptimeMillis()
        if (graceLeft > 0 && ShizukuManager.state.value != ShizukuManager.State.NOT_INSTALLED) {
            mainHandler.postDelayed({ maybeStartLogStream() }, graceLeft)
            return
        }

        // Android 13+ asks the user to approve log access, and auto-declines requests made
        // while the app is in the background. Only start when SaneLink is on screen.
        val needsForeground = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        if (needsForeground && !isAppInForeground) {
            _status.update { it.copy(logStreamNeedsAppOpen = true) }
            return
        }
        startLogStream(ctx.packageName)
    }

    private fun startLogStream(packageName: String) {
        // Android 13+ shows a consent prompt for log access and doesn't report the answer:
        // stream a probe tag too, so seeing another process's line proves access was allowed.
        val needsConsent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val ownPid = android.os.Process.myPid()
        val process = try {
            // Start a few seconds back so SaneLink's own recent launch lines (logged by the system)
            // count as proof when Android already allowed access and shows no prompt.
            val since = System.currentTimeMillis() - if (needsConsent) PROBE_LOOKBACK_MS else 0L
            // The probe tag also shows later whether logs still flow (see onAppLaunched)
            ProcessBuilder(ClipboardLogParser.buildLogcatCommand(since, includeProbe = true))
                .redirectErrorStream(true)
                .start()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start logcat", e)
            return
        }
        logcatProcess = process
        logReaderStartedAt = SystemClock.uptimeMillis()
        _status.update { it.copy(logStreamRunning = true, logStreamNeedsAppOpen = false) }
        awaitingLogConsent = needsConsent
        if (needsConsent) {
            mainHandler.removeCallbacks(consentCheck)
            mainHandler.postDelayed(consentCheck, CONSENT_CHECK_MS)
        }

        // Ends with its stream: stopLogStream only has to close the process
        Thread({
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (ClipboardLogParser.isFromOtherProcess(line, ownPid)) {
                            lastForeignLineAt = SystemClock.uptimeMillis()
                            if (awaitingLogConsent || _status.value.logsSilent) mainHandler.post { onLogAccessConfirmed() }
                        }
                        if (ClipboardLogParser.isClipboardDenialFor(line, packageName)) {
                            mainHandler.post { onSystemClipboardSignal() }
                        }
                    }
                }
            } catch (_: Exception) {
                // Stream closed
            } finally {
                onLogStreamEnded(process)
            }
        }, "SaneLink-logcat").apply {
            isDaemon = true
            start()
        }
    }

    private fun onLogStreamEnded(process: Process) {
        mainHandler.post {
            if (logcatProcess !== process) return@post
            logcatProcess = null
            _status.update { it.copy(logStreamRunning = false) }
            // Unexpected exit while the service still runs: retry later.
            if (appContext != null) {
                mainHandler.postDelayed({ maybeStartLogStream() }, LOGCAT_RESTART_DELAY_MS)
            }
        }
    }

    private fun stopLogStream() {
        awaitingLogConsent = false
        mainHandler.removeCallbacks(consentCheck)
        val process = logcatProcess
        logcatProcess = null
        try {
            process?.destroy()
        } catch (_: Exception) {
        }
        _status.update { it.copy(logStreamRunning = false) }
    }

    private fun Process.isAliveCompat(): Boolean = try {
        exitValue()
        false
    } catch (_: IllegalThreadStateException) {
        true
    }
}
