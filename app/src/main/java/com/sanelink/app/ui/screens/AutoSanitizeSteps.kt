package com.sanelink.app.ui.screens

import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.AutoStepState

/*
 * The Auto-Sanitize setup page as plain logic: which steps exist, which are done, which can't be
 * done yet, and the one step the page asks for next. Badges, sublines, actions and the single
 * filled button all read from here, so they can't disagree.
 */

/** Overall state of background cleaning, derived from the live monitor status. */
internal enum class AutoSanitizeState { PAUSED, NEEDS_SETUP, BLOCKED, PARTIAL, FULL }

/** How copies are currently detected, for display. */
internal enum class DetectionMethod {
    DIRECT, SHIZUKU, ADB, COPY_BUTTONS,

    /** Nothing: copies are noticed, but the phone keeps SaneLink's reader from opening to read them. */
    BLOCKED,
    NONE
}

/** The two ways to catch copied selected text on Android 10+. */
internal enum class AutoCopyPath { SHIZUKU, ADB }

/**
 * Every row of the setup page. Lite has no ACCESSIBILITY. The ADB path is device logs: access
 * (ADB_COMMAND), the log prompt and, on Android 13+ without the accessibility service, NOTIFY.
 */
internal enum class AutoStep { ACCESSIBILITY, SHIZUKU_INSTALL, SHIZUKU_START, SHIZUKU_ALLOW, ADB_COMMAND, ADB_PROMPT, NOTIFY, BATTERY }

/** What the page knows right now. */
internal data class AutoSetupFacts(
    val serviceEnabled: Boolean,
    /** Android 10+: selected text needs Shizuku or the ADB grant to be caught. */
    val catchesSelectedText: Boolean,
    /** Android 13+: Android asks before letting SaneLink read device logs. */
    val asksForLogs: Boolean,
    val shizuku: ShizukuManager.State,
    val status: ClipboardMonitor.Status,
    /** Exempt from battery optimization. */
    val exempt: Boolean,
    /** Shizuku's shell process cleans every copy itself, so the service isn't needed. */
    val shizukuCleaning: Boolean = false,
    /** The lite build: there is no accessibility service to turn on. */
    val lite: Boolean = false,
    /** Shizuku couldn't grant log access: some phones don't let it. */
    val logsRefused: Boolean = false,
    /** "Display over other apps" is allowed: device logs need it while the service is off. */
    val overlayGranted: Boolean = false,
    /** Android 13+: SaneLink may post its "open SaneLink to keep cleaning" notice. */
    val notificationsGranted: Boolean = true
)

internal val AutoSetupFacts.shizukuLive: Boolean
    get() = shizuku == ShizukuManager.State.ACTIVE || status.shizukuActive

/** Shizuku can give what device logs need, so nobody has to run a command. */
internal val AutoSetupFacts.shizukuGrantsLogs: Boolean
    get() = shizukuLive && !logsRefused

/** Everything device logs need is granted. The accessibility service makes the overlay unnecessary. */
private val AutoSetupFacts.logsGranted: Boolean
    get() = status.logAccessGranted && (serviceEnabled || overlayGranted)

internal val AutoSetupFacts.adbLive: Boolean
    get() = logsGranted && !status.logAccessDenied

/** Why granted device logs don't catch copies on this phone right now. */
internal enum class LogTrouble {
    /** The phone blocked SaneLink's reader from opening in the background. */
    BLOCKED,

    /** Logs stopped reaching SaneLink. */
    SILENT
}

internal val AutoSetupFacts.logTrouble: LogTrouble?
    get() = when {
        !adbLive -> null
        // The service's log reader isn't running, because Shizuku took over
        serviceEnabled && shizukuLive -> null
        status.readerBlocked -> LogTrouble.BLOCKED
        status.logsSilent -> LogTrouble.SILENT
        else -> null
    }

/**
 * What's wrong, on the step that explains it: Android 13+'s log prompt, or the command itself on
 * older phones, which have no prompt step. A blocked reader stops the copy buttons too, so
 * without device logs it's the accessibility service's to say.
 */
internal fun AutoSetupFacts.troubleAt(step: AutoStep): LogTrouble? = when (step) {
    AutoStep.ACCESSIBILITY -> LogTrouble.BLOCKED.takeIf { method == DetectionMethod.BLOCKED && logTrouble == null }
    else -> logTrouble.takeIf { step == if (asksForLogs) AutoStep.ADB_PROMPT else AutoStep.ADB_COMMAND }
}

/**
 * The ADB path is proven, not just granted. Android 13+ asks before letting SaneLink read device
 * logs and doesn't report the answer, so until the log reader confirms access the prompt may
 * still be open. Until the service is connected the reader can't start, so the grant is all there
 * is to see.
 */
internal val AutoSetupFacts.adbConfirmed: Boolean
    // Also not while the phone keeps logs or the reader from SaneLink
    get() = adbLive && logTrouble == null && (
        !asksForLogs ||
            // Without the service: Android approves each log reader on its own, and a Shizuku
            // signal also sets "verified", so only SaneLink's own running reader proves the
            // prompt was answered
            (status.logStreamVerified && (serviceEnabled || status.logStreamRunning)) ||
            (serviceEnabled && !status.serviceConnected)
        )

/** How copies are caught right now. */
internal val AutoSetupFacts.method: DetectionMethod
    get() = when {
        // Shizuku's shell process cleans every copy itself: no accessibility needed
        shizukuCleaning -> DetectionMethod.SHIZUKU
        // Below Android 10 full cleans only through its service; lite needs nothing there
        !catchesSelectedText -> if (lite || serviceEnabled) DetectionMethod.DIRECT else DetectionMethod.NONE
        serviceEnabled && shizukuLive && !status.readerBlocked -> DetectionMethod.SHIZUKU
        // Every way but Shizuku cleaning by itself opens the reader, also for a tapped copy button
        status.readerBlocked && (adbLive || serviceEnabled) -> DetectionMethod.BLOCKED
        adbLive && logTrouble == null -> DetectionMethod.ADB
        // Without the service there is no other way to notice copies: never partly set up
        !serviceEnabled -> DetectionMethod.NONE
        else -> DetectionMethod.COPY_BUTTONS
    }

internal fun AutoSetupFacts.state(autoEnabled: Boolean): AutoSanitizeState = when {
    !autoEnabled -> AutoSanitizeState.PAUSED
    method == DetectionMethod.NONE -> AutoSanitizeState.NEEDS_SETUP
    method == DetectionMethod.BLOCKED -> AutoSanitizeState.BLOCKED
    method == DetectionMethod.COPY_BUTTONS -> AutoSanitizeState.PARTIAL
    else -> AutoSanitizeState.FULL
}

/**
 * What SaneLink's own log reader is doing once READ_LOGS is granted, or null when there is
 * nothing to add. A declined Android 13+ prompt is the caller's to say first.
 */
internal fun logStreamDetail(status: ClipboardMonitor.Status, serviceEnabled: Boolean = true): String? = when {
    // Without the service, the watcher runs whenever Auto-Sanitize is on and access is complete
    !status.serviceConnected -> if (serviceEnabled) "starts once Accessibility is on" else "starts once Auto-Sanitize is on"
    status.logStreamVerified -> "verified"
    status.logStreamRunning -> "waiting for Android to confirm…"
    status.logStreamNeedsAppOpen -> "starting while SaneLink is open…"
    else -> null
}

internal fun AutoSetupFacts.pathSteps(path: AutoCopyPath): List<AutoStep> = when (path) {
    AutoCopyPath.SHIZUKU -> listOf(AutoStep.SHIZUKU_INSTALL, AutoStep.SHIZUKU_START, AutoStep.SHIZUKU_ALLOW)
    AutoCopyPath.ADB -> buildList {
        add(AutoStep.ADB_COMMAND)
        if (asksForLogs) add(AutoStep.ADB_PROMPT)
        // Without the service, after a restart: the only way to hear "open SaneLink to allow device logs"
        if (!serviceEnabled && asksForLogs) add(AutoStep.NOTIFY)
    }
}

internal fun AutoSetupFacts.isDone(step: AutoStep): Boolean = when (step) {
    AutoStep.ACCESSIBILITY -> serviceEnabled && troubleAt(step) == null
    AutoStep.SHIZUKU_INSTALL -> shizuku != ShizukuManager.State.NOT_INSTALLED || status.shizukuActive
    AutoStep.SHIZUKU_START -> shizuku in StartedStates || status.shizukuActive
    AutoStep.SHIZUKU_ALLOW -> shizuku == ShizukuManager.State.READY || shizukuLive
    AutoStep.ADB_COMMAND -> logsGranted && troubleAt(step) == null
    AutoStep.ADB_PROMPT -> adbConfirmed
    AutoStep.NOTIFY -> notificationsGranted
    AutoStep.BATTERY -> exempt
}

private val StartedStates = setOf(
    ShizukuManager.State.PERMISSION_REQUIRED,
    ShizukuManager.State.READY,
    ShizukuManager.State.ACTIVE
)

/** Whether a step can be done yet (its prerequisite is done). */
internal fun AutoSetupFacts.isReady(step: AutoStep): Boolean = when (step) {
    AutoStep.SHIZUKU_START -> isDone(AutoStep.SHIZUKU_INSTALL)
    AutoStep.SHIZUKU_ALLOW -> isDone(AutoStep.SHIZUKU_START)
    // Without the service: while Shizuku cleans, SaneLink's own log reader doesn't run, so
    // Android can't ask yet
    AutoStep.ADB_PROMPT -> isDone(AutoStep.ADB_COMMAND) && (serviceEnabled || !shizukuCleaning)
    // Asked once device logs are in use, so it isn't one more thing to do up front
    AutoStep.NOTIFY -> isDone(AutoStep.ADB_COMMAND)
    else -> true
}

/** The path the live state points at, until the user picks one. */
internal fun AutoSetupFacts.livePath(): AutoCopyPath =
    // Also with the log prompt declined: its "Ask again" is what's left to do
    if ((logsGranted && !shizukuLive) || (status.logAccessGranted && shizuku == ShizukuManager.State.NOT_INSTALLED)) {
        AutoCopyPath.ADB
    } else {
        AutoCopyPath.SHIZUKU
    }

/** Something of [path] is already in place, so setup goes on there instead of starting over. */
private fun AutoSetupFacts.isStarted(path: AutoCopyPath): Boolean = when (path) {
    AutoCopyPath.SHIZUKU -> isDone(AutoStep.SHIZUKU_INSTALL)
    AutoCopyPath.ADB -> status.logAccessGranted || overlayGranted
}

/**
 * The accessibility service is the step to ask for: it's on but blocked, or it's off, nothing
 * else cleans copies and no other way was started. It's the easiest one to begin with.
 */
private fun AutoSetupFacts.needsAccessibility(path: AutoCopyPath): Boolean = when {
    lite || isDone(AutoStep.ACCESSIBILITY) -> false
    serviceEnabled || !catchesSelectedText -> true
    else -> !shizukuCleaning && !adbConfirmed && !isStarted(path)
}

/** The one step the page asks for next, or null when nothing is left. */
internal fun AutoSetupFacts.nextStep(path: AutoCopyPath): AutoStep? = when {
    needsAccessibility(path) -> AutoStep.ACCESSIBILITY
    // Without the service, device logs are the backup for when Shizuku stops, so their path leads
    // with its steps
    catchesSelectedText && !adbConfirmed && (!shizukuLive || (!serviceEnabled && path == AutoCopyPath.ADB)) ->
        pathSteps(path).firstOrNull { !isDone(it) && isReady(it) } ?: if (!exempt) AutoStep.BATTERY else null
    // Device logs in use without the service: the restart notice comes before the battery exemption
    !serviceEnabled && path == AutoCopyPath.ADB && adbLive && asksForLogs && !notificationsGranted -> AutoStep.NOTIFY
    !exempt -> AutoStep.BATTERY
    else -> null
}

internal fun AutoSetupFacts.stateOf(step: AutoStep, path: AutoCopyPath): AutoStepState = when {
    isDone(step) -> AutoStepState.DONE
    !isReady(step) -> AutoStepState.LATER
    step == nextStep(path) -> AutoStepState.NEXT
    else -> AutoStepState.TODO
}
