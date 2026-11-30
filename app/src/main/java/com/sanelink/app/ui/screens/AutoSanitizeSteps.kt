package com.sanelink.app.ui.screens

import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.AutoStepState

/*
 * The Auto-Sanitize setup page as plain logic: which steps exist, which are done, which can't be
 * done yet, and the one step the page asks for next. Badges, sublines, actions and the single
 * filled button all read from here, so they can't disagree.
 */

/** The two ways to catch copied selected text on Android 10+. */
internal enum class AutoCopyPath { SHIZUKU, ADB }

/** Every row of the setup page. */
internal enum class AutoStep { ACCESSIBILITY, SHIZUKU_INSTALL, SHIZUKU_START, SHIZUKU_ALLOW, ADB_COMMAND, ADB_PROMPT, BATTERY }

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
    /** Shizuku's shell process cleans every copy itself, so the service is optional. */
    val shizukuCleaning: Boolean = false
)

internal val AutoSetupFacts.shizukuLive: Boolean
    get() = shizuku == ShizukuManager.State.ACTIVE || status.shizukuActive

internal val AutoSetupFacts.adbLive: Boolean
    get() = status.logAccessGranted && !status.logAccessDenied

/**
 * The ADB path is proven, not just granted. Android 13+ asks before letting SaneLink read device
 * logs and doesn't report the answer, so until the log reader confirms access the prompt may
 * still be open. Without the service the reader can't start, so the grant is all there is to see.
 */
internal val AutoSetupFacts.adbConfirmed: Boolean
    get() = adbLive && (!asksForLogs || status.logStreamVerified || !status.serviceConnected)

/**
 * What SaneLink's own log reader is doing once READ_LOGS is granted, or null when there is
 * nothing to add. A declined Android 13+ prompt is the caller's to say first.
 */
internal fun logStreamDetail(status: ClipboardMonitor.Status): String? = when {
    !status.serviceConnected -> "starts once Accessibility is on"
    status.logStreamVerified -> "verified"
    status.logStreamRunning -> "waiting for Android to confirm…"
    status.logStreamNeedsAppOpen -> "starting while SaneLink is open…"
    else -> null
}

internal fun AutoSetupFacts.pathSteps(path: AutoCopyPath): List<AutoStep> = when (path) {
    AutoCopyPath.SHIZUKU -> listOf(AutoStep.SHIZUKU_INSTALL, AutoStep.SHIZUKU_START, AutoStep.SHIZUKU_ALLOW)
    AutoCopyPath.ADB -> if (asksForLogs) listOf(AutoStep.ADB_COMMAND, AutoStep.ADB_PROMPT) else listOf(AutoStep.ADB_COMMAND)
}

internal fun AutoSetupFacts.isDone(step: AutoStep): Boolean = when (step) {
    AutoStep.ACCESSIBILITY -> serviceEnabled
    AutoStep.SHIZUKU_INSTALL -> shizuku != ShizukuManager.State.NOT_INSTALLED || status.shizukuActive
    AutoStep.SHIZUKU_START -> shizuku in StartedStates || status.shizukuActive
    AutoStep.SHIZUKU_ALLOW -> shizuku == ShizukuManager.State.READY || shizukuLive
    AutoStep.ADB_COMMAND -> status.logAccessGranted
    AutoStep.ADB_PROMPT -> adbConfirmed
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
    AutoStep.ADB_PROMPT -> status.logAccessGranted
    else -> true
}

/** The path the live state points at, until the user picks one. */
internal fun AutoSetupFacts.livePath(): AutoCopyPath =
    if ((adbLive && !shizukuLive) || (status.logAccessGranted && shizuku == ShizukuManager.State.NOT_INSTALLED)) {
        AutoCopyPath.ADB
    } else {
        AutoCopyPath.SHIZUKU
    }

/** The one step the page asks for next, or null when nothing is left. */
internal fun AutoSetupFacts.nextStep(path: AutoCopyPath): AutoStep? = when {
    !serviceEnabled -> AutoStep.ACCESSIBILITY
    catchesSelectedText && !shizukuLive && !adbConfirmed ->
        pathSteps(path).firstOrNull { !isDone(it) && isReady(it) } ?: if (!exempt) AutoStep.BATTERY else null
    !exempt -> AutoStep.BATTERY
    else -> null
}

internal fun AutoSetupFacts.stateOf(step: AutoStep, path: AutoCopyPath): AutoStepState = when {
    isDone(step) -> AutoStepState.DONE
    !isReady(step) -> AutoStepState.LATER
    step == nextStep(path) -> AutoStepState.NEXT
    else -> AutoStepState.TODO
}
