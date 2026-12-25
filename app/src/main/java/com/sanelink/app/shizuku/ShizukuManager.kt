package com.sanelink.app.shizuku

import android.Manifest
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.sanelink.app.BuildConfig
import com.sanelink.app.edition.LogModeAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import java.util.concurrent.Executors

/**
 * App-side bridge to Shizuku.
 *
 * When Shizuku is running and SaneLink has its permission, we bind [ShellService] (shell
 * privileges). In clean mode ([startCleaning]) the shell process cleans every copied link
 * itself, so automatic cleaning needs no accessibility service; it stays up as a Shizuku
 * daemon while SaneLink's own process comes and goes. Otherwise it streams clipboard-change
 * signals back to the clipboard monitor. As a bonus the shell service also grants `READ_LOGS`
 * so the ADB path keeps working if Shizuku stops later (see [grantLogsWhenAway]).
 */
object ShizukuManager {

    /** Official Shizuku's package. Only for "get Shizuku" links: forks may rename or hide theirs. */
    const val OFFICIAL_PACKAGE = "moe.shizuku.privileged.api"
    private const val TAG = "SaneLinkShizuku"
    private const val PERMISSION_REQUEST_CODE = 4127
    private const val MIN_SHIZUKU_VERSION = 11
    private const val WATCH_RESTART_DELAY_MS = 3_000L
    /**
     * How long SaneLink must have been off screen before it may be closed for `READ_LOGS`: long
     * enough for a rotation or a cold start, short enough to run before Android 14 freezes a
     * background app (10 seconds).
     */
    private const val LOGS_GRANT_DELAY_MS = 5_000L

    enum class State {
        /** Shizuku app isn't installed. */
        NOT_INSTALLED,

        /** Installed but its service isn't started (e.g. after a reboot). */
        NOT_RUNNING,

        /** Running, SaneLink hasn't been allowed yet. */
        PERMISSION_REQUIRED,

        /** Allowed; waiting for the background service to need it or to connect. */
        READY,

        /** Shell service is streaming clipboard signals. */
        ACTIVE,

        /** Shizuku version too old or the service failed. */
        UNAVAILABLE
    }

    private val _state = MutableStateFlow(State.NOT_INSTALLED)
    val state: StateFlow<State> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var wantWatching = false
    private var shellService: IShellService? = null
    private var onSignal: (() -> Unit)? = null
    private var onActiveChanged: ((Boolean) -> Unit)? = null

    // Clean mode
    private var wantCleaning = false
    private var cleaningRules: (() -> String?)? = null
    private var cleaningEnabled = true
    private var onCleaned: ((String) -> Unit)? = null
    private val _cleaning = MutableStateFlow(false)
    /** True while the shell process cleans copied links itself (no accessibility needed). */
    val cleaning: StateFlow<Boolean> = _cleaning.asStateFlow()

    private val _logsRefused = MutableStateFlow(false)
    /** True once Shizuku tried to grant `READ_LOGS` and this phone didn't let it. */
    val logsRefused: StateFlow<Boolean> = _logsRefused.asStateFlow()

    private val cleanCallback = object : IShellCleanCallback.Stub() {
        override fun onCleaned(eventJson: String) {
            mainHandler.post { onCleaned?.invoke(eventJson) }
        }
    }

    private val serviceArgs by lazy {
        val ctx = requireNotNull(appContext)
        Shizuku.UserServiceArgs(ComponentName(ctx.packageName, ShellService::class.java.name))
            // Clean mode keeps working while SaneLink's own process is gone
            .daemon(true)
            .processNameSuffix("shizuku")
            .tag("sanelink-shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    /** Binder calls into the shell process can block (pm grant spawns a process); keep them off the main thread. */
    private val ipcExecutor = Executors.newSingleThreadExecutor { Thread(it, "SaneLink-shizuku-ipc") }

    private val signalCallback = object : IClipboardSignalCallback.Stub() {
        override fun onClipboardChanged() {
            mainHandler.post { onSignal?.invoke() }
        }

        override fun onWatchStopped() {
            // The shell log reader died: report it and try to start it again shortly.
            mainHandler.post {
                if (shellService == null || !wantWatching) return@post
                setActive(false, State.READY)
                mainHandler.postDelayed({ startWatchInBackground() }, WATCH_RESTART_DELAY_MS)
            }
        }
    }

    private fun startWatchInBackground() {
        val service = shellService ?: return
        val ctx = appContext ?: return
        ipcExecutor.execute {
            val started = try {
                wantWatching && service.startClipboardWatch(ctx.packageName, signalCallback)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start Shizuku clipboard watch", e)
                false
            }
            mainHandler.post {
                if (shellService !== service) return@post
                setActive(started, if (started) State.ACTIVE else State.READY)
            }
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = binder?.takeIf { it.pingBinder() }?.let { IShellService.Stub.asInterface(it) }
            if (service == null) {
                setActive(false, State.UNAVAILABLE)
                return
            }
            shellService = service
            if (wantCleaning) startCleaningInBackground()
            if (wantWatching) startWatchInBackground()
            grantLogsWhenAway()
        }

        override fun onServiceDisconnected(name: ComponentName?) = dropService()
    }

    private val binderReceived = Shizuku.OnBinderReceivedListener {
        refresh() // binds when allowed and wanted
    }

    private val binderDead = Shizuku.OnBinderDeadListener { dropShizuku(computeState()) }

    private val permissionResult = Shizuku.OnRequestPermissionResultListener { code, _ ->
        if (code != PERMISSION_REQUEST_CODE) return@OnRequestPermissionResultListener
        refresh() // binds when allowed and wanted
    }

    /** Called once from [com.sanelink.app.SaneLinkApp.onCreate]. */
    fun init(context: Context) {
        appContext = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky(binderReceived, mainHandler)
        Shizuku.addBinderDeadListener(binderDead, mainHandler)
        Shizuku.addRequestPermissionResultListener(permissionResult, mainHandler)
        refresh()
    }

    /**
     * Starts streaming clipboard signals through Shizuku whenever it is available.
     * [onClipboardSignal] runs on the main thread; [onActive] reports whether Shizuku is
     * currently the active signal source.
     */
    fun startWatching(onClipboardSignal: () -> Unit, onActive: (Boolean) -> Unit) {
        wantWatching = true
        onSignal = onClipboardSignal
        onActiveChanged = onActive
        // Clean mode may have connected already: then only the watch has to start
        if (shellService != null) startWatchInBackground() else bindIfPossible()
    }

    fun stopWatching() {
        wantWatching = false
        try {
            shellService?.stopClipboardWatch()
        } catch (_: Exception) {
        }
        if (wantCleaning) {
            // The shell process is still cleaning: keep it, only the signal stream stops
            onSignal = null
            onActiveChanged = null
            return
        }
        if (Shizuku.pingBinder()) {
            try {
                Shizuku.unbindUserService(serviceArgs, connection, true)
            } catch (_: Exception) {
            }
        }
        dropService()
        onSignal = null
        onActiveChanged = null
    }

    /**
     * Clean mode: the shell process cleans every copied link itself with the rules from
     * [rules] (JSON [ShellRules], null until they are loaded). [onCleanedLink] gets each cleaned
     * link as JSON [ShellCleanEvent] on the main thread, including those cleaned while SaneLink
     * wasn't running.
     */
    fun startCleaning(rules: () -> String?, enabled: Boolean, onCleanedLink: (String) -> Unit) {
        wantCleaning = true
        cleaningRules = rules
        cleaningEnabled = enabled
        onCleaned = onCleanedLink
        if (shellService != null) startCleaningInBackground() else bindIfPossible()
    }

    /** New rules, or protection paused or resumed. */
    fun updateCleaning(enabled: Boolean) {
        cleaningEnabled = enabled
        val service = shellService ?: return
        if (!wantCleaning) return
        val rules = cleaningRules?.invoke() ?: return
        ipcExecutor.execute {
            try {
                service.updateCleaning(rules, enabled)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to update Shizuku clean mode", e)
            }
        }
    }

    private fun startCleaningInBackground() {
        val service = shellService ?: return
        val rules = cleaningRules?.invoke() ?: return
        val enabled = cleaningEnabled
        ipcExecutor.execute {
            val started = try {
                service.startCleaning(rules, enabled, cleanCallback)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start Shizuku clean mode", e)
                false
            }
            // Links cleaned while SaneLink was away
            val missed = if (started) {
                try {
                    service.drainCleaned()
                } catch (_: Exception) {
                    null
                }
            } else null
            if (!started) Log.w(TAG, "Shizuku clean mode didn't start")
            mainHandler.post {
                if (shellService !== service) return@post
                _cleaning.value = started
                if (started) _state.value = State.ACTIVE
                missed?.let { json -> splitEvents(json).forEach { onCleaned?.invoke(it) } }
            }
        }
    }

    /** The events in a JSON array the shell process returned, each still as JSON. */
    private fun splitEvents(json: String): List<String> = try {
        val array = shellJson.parseToJsonElement(json) as kotlinx.serialization.json.JsonArray
        array.map { it.toString() }
    } catch (_: Exception) {
        emptyList()
    }

    /** Re-evaluates install / running / permission state (e.g. when the settings page resumes). */
    fun refresh() {
        val current = computeState()
        if (_state.value == State.ACTIVE && shellService != null) {
            if (current == State.READY) return // still allowed and connected
            // Access was revoked (or Shizuku stopped) while we were connected: drop the link.
            dropShizuku(current)
            return
        }
        _state.value = current
        // Allowed from the Shizuku app itself, with no result sent to us: connect now
        if (current == State.READY && shellService == null && (wantWatching || wantCleaning)) bindIfPossible()
    }

    /** Shows Shizuku's permission dialog. Call from the UI. */
    fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            refresh()
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refresh() // connects if clean mode or the watch is waiting for it
            } else {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to request Shizuku permission", e)
        }
    }

    /**
     * Grants `READ_LOGS`, the fallback for when Shizuku stops later, once SaneLink has been off
     * screen for a moment: Android closes an app that gets it, and nobody should see that happen.
     * Cleaning goes on meanwhile, since the shell process isn't part of SaneLink's. Called when
     * the shell service connects and whenever one of SaneLink's screens goes away.
     */
    fun grantLogsWhenAway() {
        val ctx = appContext ?: return
        mainHandler.removeCallbacks(logsGrant)
        if (shellService != null && !LogModeAccess.logsGranted(ctx)) mainHandler.postDelayed(logsGrant, LOGS_GRANT_DELAY_MS)
    }

    private val logsGrant = Runnable {
        val service = shellService ?: return@Runnable // Shizuku stopped: again on the next connection
        val ctx = appContext ?: return@Runnable
        ipcExecutor.execute {
            // Open again, still open, or waiting behind a dark screen: the next time it goes away
            val awake = ctx.getSystemService(PowerManager::class.java)?.isInteractive != false
            if (awake && !isOnScreen()) grantLogs(service, ctx)
        }
    }

    /**
     * Whether SaneLink is what the user is looking at, or will be when the screen turns back on.
     * Android's own word for it, as that's already right while a screen is still being opened.
     */
    private fun isOnScreen(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
            info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_TOP_SLEEPING
    }

    /** `READ_LOGS`, unless SaneLink has it already. Android closes SaneLink when this grants it. */
    private fun grantLogs(service: IShellService, ctx: Context) {
        if (LogModeAccess.logsGranted(ctx)) return
        try {
            // Granted: this process is on its way out, so only a refusal has anyone to tell
            _logsRefused.value = service.grantPermission(ctx.packageName, Manifest.permission.READ_LOGS) != 0
        } catch (e: Exception) {
            Log.w(TAG, "Unable to grant READ_LOGS through Shizuku", e)
        }
    }

    /**
     * Allows "Display over other apps", which device-log cleaning needs to open the invisible
     * reader from the background, and tells [onDone] (main thread) whether that worked. The
     * other half, READ_LOGS, follows by itself once SaneLink is off screen ([grantLogsWhenAway]).
     */
    fun grantOverlay(onDone: (Boolean) -> Unit) {
        val service = shellService
        val ctx = appContext
        if (service == null || ctx == null) {
            onDone(false)
            return
        }
        ipcExecutor.execute {
            val overlay = try {
                service.setAppOp(ctx.packageName, "SYSTEM_ALERT_WINDOW", "allow") == 0
            } catch (e: Exception) {
                // An older shell helper without this call: it's replaced on the next update
                Log.w(TAG, "Unable to allow display over other apps through Shizuku", e)
                false
            }
            mainHandler.post { onDone(overlay) }
        }
    }

    /**
     * Opens the installed Shizuku app, official or a fork, and returns false if there is none
     * or it has no launcher screen.
     */
    fun open(context: Context): Boolean {
        val pkg = installedPackage(context) ?: return false
        // getLaunchIntentForPackage only sees packages visible to us (Android 11+), and we
        // declare none for Shizuku. startActivity resolves the intent without that filter.
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open Shizuku ($pkg)", e)
            false
        }
    }

    private fun bindIfPossible() {
        if (computeState() != State.READY) {
            refresh()
            return
        }
        if (shellService != null) return
        try {
            Shizuku.bindUserService(serviceArgs, connection)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to bind Shizuku user service", e)
            _state.value = State.UNAVAILABLE
        }
    }

    /** The shell service is gone or let go: nothing cleans or streams signals through it now. */
    private fun dropService(newState: State = computeState()) {
        shellService = null
        _cleaning.value = false
        setActive(false, newState)
    }

    /**
     * Shizuku stopped or no longer allows SaneLink. Our shell helper is its own process and would
     * go on cleaning and reading logs; its binder is still reachable directly, so ask it to exit.
     * This runs once, only when Shizuku goes away: no polling, nothing extra in the background.
     */
    private fun dropShizuku(newState: State) {
        shellService?.let { orphan ->
            ipcExecutor.execute {
                try {
                    orphan.destroy()
                } catch (_: Exception) {
                    // Already gone, or exited while answering
                }
            }
        }
        dropService(newState)
    }

    private fun setActive(active: Boolean, newState: State) {
        _state.value = newState
        onActiveChanged?.invoke(active)
    }

    private fun computeState(): State {
        val ctx = appContext ?: return State.NOT_INSTALLED
        if (!isInstalled(ctx)) return State.NOT_INSTALLED
        if (!Shizuku.pingBinder()) return State.NOT_RUNNING
        return try {
            when {
                Shizuku.isPreV11() || Shizuku.getVersion() < MIN_SHIZUKU_VERSION -> State.UNAVAILABLE
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> State.PERMISSION_REQUIRED
                else -> State.READY
            }
        } catch (_: Exception) {
            State.NOT_RUNNING
        }
    }

    /**
     * Shizuku is found by the permission it declares, not by package name: forks rename or
     * hide their package, but every build declares this permission. Permission lookups aren't
     * filtered by package visibility (Android 11+), so this needs no manifest `<queries>`.
     */
    private fun shizukuPermission(context: Context): PermissionInfo? =
        runCatching { context.packageManager.getPermissionInfo(ShizukuProvider.PERMISSION, 0) }.getOrNull()

    private fun isInstalled(context: Context): Boolean = shizukuPermission(context) != null

    /** Package of the installed Shizuku app, official or a fork, or null if there is none. */
    private fun installedPackage(context: Context): String? = shizukuPermission(context)?.packageName
}
