package com.sanelink.app.ui.screens

import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.AutoStepState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSanitizeStepsTest {

    private fun facts(
        serviceEnabled: Boolean = true,
        catchesSelectedText: Boolean = true,
        asksForLogs: Boolean = true,
        shizuku: ShizukuManager.State = ShizukuManager.State.NOT_INSTALLED,
        status: ClipboardMonitor.Status = ClipboardMonitor.Status(),
        exempt: Boolean = false,
        overlay: Boolean = false,
        notifications: Boolean = false,
        lite: Boolean = false
    ) = AutoSetupFacts(
        serviceEnabled, catchesSelectedText, asksForLogs, shizuku, status, exempt,
        lite = lite, overlayGranted = overlay, notificationsGranted = notifications
    )

    private fun AutoSetupFacts.nexts(path: AutoCopyPath) =
        AutoStep.entries.filter { stateOf(it, path) == AutoStepState.NEXT }

    @Test
    fun `service off asks for accessibility first and nothing else`() {
        val f = facts(serviceEnabled = false)
        for (path in AutoCopyPath.entries) {
            assertEquals(listOf(AutoStep.ACCESSIBILITY), f.nexts(path))
        }
    }

    @Test
    fun `shizuku not installed asks to install and waits on the rest`() {
        val f = facts()
        val p = AutoCopyPath.SHIZUKU
        assertEquals(AutoStepState.NEXT, f.stateOf(AutoStep.SHIZUKU_INSTALL, p))
        assertEquals(AutoStepState.LATER, f.stateOf(AutoStep.SHIZUKU_START, p))
        assertEquals(AutoStepState.LATER, f.stateOf(AutoStep.SHIZUKU_ALLOW, p))
        assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.ACCESSIBILITY, p))
        assertEquals(AutoStepState.TODO, f.stateOf(AutoStep.BATTERY, p))
    }

    @Test
    fun `shizuku waiting for permission asks to allow`() {
        val f = facts(shizuku = ShizukuManager.State.PERMISSION_REQUIRED)
        val p = AutoCopyPath.SHIZUKU
        assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.SHIZUKU_INSTALL, p))
        assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.SHIZUKU_START, p))
        assertEquals(AutoStepState.NEXT, f.stateOf(AutoStep.SHIZUKU_ALLOW, p))
    }

    @Test
    fun `shizuku that couldn't connect asks to start it again`() {
        val f = facts(shizuku = ShizukuManager.State.UNAVAILABLE)
        assertEquals(AutoStep.SHIZUKU_START, f.nextStep(AutoCopyPath.SHIZUKU))
    }

    @Test
    fun `shizuku allowed while connecting moves on to battery`() {
        val f = facts(shizuku = ShizukuManager.State.READY)
        assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.SHIZUKU_ALLOW, AutoCopyPath.SHIZUKU))
        assertEquals(AutoStep.BATTERY, f.nextStep(AutoCopyPath.SHIZUKU))
    }

    @Test
    fun `declined log prompt asks again`() {
        val f = facts(status = ClipboardMonitor.Status(logAccessGranted = true, logAccessDenied = true))
        val p = AutoCopyPath.ADB
        assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.ADB_COMMAND, p))
        assertEquals(AutoStepState.NEXT, f.stateOf(AutoStep.ADB_PROMPT, p))
    }

    @Test
    fun `log prompt stays next while Android hasn't confirmed the answer`() {
        // Granted, the reader is running and Android's prompt may still be open
        val waiting = facts(
            status = ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamRunning = true)
        )
        val p = AutoCopyPath.ADB
        assertEquals(AutoStepState.DONE, waiting.stateOf(AutoStep.ADB_COMMAND, p))
        assertEquals(AutoStepState.NEXT, waiting.stateOf(AutoStep.ADB_PROMPT, p))
        assertEquals(AutoStep.ADB_PROMPT, waiting.nextStep(p))

        val confirmed = waiting.copy(status = waiting.status.copy(logStreamVerified = true))
        assertEquals(AutoStepState.DONE, confirmed.stateOf(AutoStep.ADB_PROMPT, p))
        assertEquals(AutoStep.BATTERY, confirmed.nextStep(p))
    }

    @Test
    fun `below android 13 the grant alone is the whole adb path`() {
        val f = facts(
            asksForLogs = false,
            status = ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamRunning = true)
        )
        assertTrue(f.adbConfirmed)
        assertEquals(AutoStep.BATTERY, f.nextStep(AutoCopyPath.ADB))
    }

    @Test
    fun `log stream detail says what the reader is doing`() {
        assertEquals("starts once Accessibility is on", logStreamDetail(ClipboardMonitor.Status(logAccessGranted = true)))
        assertEquals(
            "starts once Auto-Sanitize is on",
            logStreamDetail(ClipboardMonitor.Status(logAccessGranted = true), serviceEnabled = false)
        )
        assertEquals(
            "verified",
            logStreamDetail(ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamVerified = true, logStreamRunning = true))
        )
        assertEquals(
            "waiting for Android to confirm…",
            logStreamDetail(ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamRunning = true))
        )
        assertEquals(
            "starting while SaneLink is open…",
            logStreamDetail(ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamNeedsAppOpen = true))
        )
        assertNull(logStreamDetail(ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true)))
    }

    @Test
    fun `state and method follow what catches copies`() {
        val adb = ClipboardMonitor.Status(serviceConnected = true, logAccessGranted = true, logStreamRunning = true)
        val off = facts(serviceEnabled = false, status = adb)
        assertEquals(DetectionMethod.NONE, off.method)
        assertEquals(AutoSanitizeState.NEEDS_SETUP, off.state(autoEnabled = true))
        assertEquals(AutoSanitizeState.PAUSED, off.state(autoEnabled = false))

        assertEquals(DetectionMethod.COPY_BUTTONS, facts().method)
        assertEquals(AutoSanitizeState.PARTIAL, facts().state(autoEnabled = true))
        // A declined log prompt leaves the copy buttons
        assertEquals(DetectionMethod.COPY_BUTTONS, facts(status = adb.copy(logAccessDenied = true)).method)

        assertEquals(DetectionMethod.ADB, facts(status = adb).method)
        assertEquals(DetectionMethod.SHIZUKU, facts(status = adb, shizuku = ShizukuManager.State.ACTIVE).method)
        // Shizuku cleans by itself, without the service
        assertEquals(DetectionMethod.SHIZUKU, off.copy(shizukuCleaning = true).method)
        assertEquals(DetectionMethod.DIRECT, facts(catchesSelectedText = false).method)
        for (f in listOf(facts(status = adb), off.copy(shizukuCleaning = true), facts(catchesSelectedText = false))) {
            assertEquals(AutoSanitizeState.FULL, f.state(autoEnabled = true))
        }
    }

    @Test
    fun `logs that stopped coming leave only the copy buttons`() {
        val working = facts(
            status = ClipboardMonitor.Status(
                serviceConnected = true, logAccessGranted = true, logStreamRunning = true, logStreamVerified = true
            )
        )
        val broken = mapOf(
            LogTrouble.SILENT to working.status.copy(logsSilent = true, logStreamVerified = false),
            LogTrouble.BLOCKED to working.status.copy(readerBlocked = true)
        )
        val p = AutoCopyPath.ADB
        for ((trouble, status) in broken) {
            val f = working.copy(status = status)
            // A blocked reader can't read a tapped copy button either
            val blocked = trouble == LogTrouble.BLOCKED
            val state = if (blocked) AutoSanitizeState.BLOCKED else AutoSanitizeState.PARTIAL
            assertEquals(state, f.state(autoEnabled = true))
            assertEquals(if (blocked) DetectionMethod.BLOCKED else DetectionMethod.COPY_BUTTONS, f.method)
            // The logs' own step says it, not the service's
            assertNull(f.troubleAt(AutoStep.ACCESSIBILITY))
            assertFalse(f.adbConfirmed)
            // The prompt step says what's wrong and stays the one to look at
            assertEquals(trouble, f.troubleAt(AutoStep.ADB_PROMPT))
            assertEquals(AutoStepState.DONE, f.stateOf(AutoStep.ADB_COMMAND, p))
            assertEquals(AutoStep.ADB_PROMPT, f.nextStep(p))

            // Below Android 13 there is no prompt step, so the command says it
            val older = f.copy(asksForLogs = false)
            assertEquals(state, older.state(autoEnabled = true))
            assertEquals(trouble, older.troubleAt(AutoStep.ADB_COMMAND))
            assertNull(older.troubleAt(AutoStep.ADB_PROMPT))
            assertEquals(AutoStep.ADB_COMMAND, older.nextStep(p))

            // Shizuku doesn't need the log reader
            val shizuku = f.copy(shizuku = ShizukuManager.State.ACTIVE, shizukuCleaning = true)
            assertEquals(AutoSanitizeState.FULL, shizuku.state(autoEnabled = true))
            assertNull(shizuku.logTrouble)
            // Without the service nothing reads logs, so that comes first
            assertNull(f.copy(serviceEnabled = false).logTrouble)
        }
        assertEquals(AutoSanitizeState.FULL, working.state(autoEnabled = true))
    }

    @Test
    fun `without device logs a blocked reader is the service's to say`() {
        val f = facts(status = ClipboardMonitor.Status(serviceConnected = true, readerBlocked = true))
        assertEquals(DetectionMethod.BLOCKED, f.method)
        assertEquals(AutoSanitizeState.BLOCKED, f.state(autoEnabled = true))
        assertEquals(LogTrouble.BLOCKED, f.troubleAt(AutoStep.ACCESSIBILITY))
        assertEquals(AutoStep.ACCESSIBILITY, f.nextStep(AutoCopyPath.ADB))
        // With the service off, turning it on comes first
        val off = f.copy(serviceEnabled = false)
        assertEquals(DetectionMethod.NONE, off.method)
        assertNull(off.troubleAt(AutoStep.ACCESSIBILITY))
        // Shizuku only noticing copies still needs the reader; cleaning them itself doesn't
        val watching = f.copy(shizuku = ShizukuManager.State.ACTIVE)
        assertEquals(AutoSanitizeState.BLOCKED, watching.state(autoEnabled = true))
        assertEquals(LogTrouble.BLOCKED, watching.troubleAt(AutoStep.ACCESSIBILITY))
        assertEquals(AutoSanitizeState.FULL, watching.copy(shizukuCleaning = true).state(autoEnabled = true))
        // Android 9 reads the clipboard without it
        assertEquals(AutoSanitizeState.FULL, f.copy(catchesSelectedText = false).state(autoEnabled = true))
    }

    @Test
    fun `log prompt waits for the command`() {
        val f = facts()
        val p = AutoCopyPath.ADB
        assertEquals(AutoStepState.NEXT, f.stateOf(AutoStep.ADB_COMMAND, p))
        assertEquals(AutoStepState.LATER, f.stateOf(AutoStep.ADB_PROMPT, p))
    }

    @Test
    fun `log access with the service off goes on with the overlay`() {
        val f = facts(serviceEnabled = false, status = ClipboardMonitor.Status(logAccessGranted = true))
        val p = AutoCopyPath.ADB
        assertEquals(DetectionMethod.NONE, f.method)
        assertEquals(AutoStepState.TODO, f.stateOf(AutoStep.ACCESSIBILITY, p))
        assertEquals(AutoStepState.NEXT, f.stateOf(AutoStep.ADB_COMMAND, p))
        assertEquals(AutoStepState.LATER, f.stateOf(AutoStep.ADB_PROMPT, p))
        // Turning the service on is enough too
        assertEquals(AutoStepState.DONE, f.copy(serviceEnabled = true).stateOf(AutoStep.ADB_COMMAND, p))
    }

    @Test
    fun `device logs clean with the service off, like in lite`() {
        val running = ClipboardMonitor.Status(
            serviceConnected = true, logAccessGranted = true, logStreamRunning = true, logStreamVerified = true
        )
        val f = facts(serviceEnabled = false, status = running, overlay = true)
        val p = AutoCopyPath.ADB
        assertEquals(DetectionMethod.ADB, f.method)
        assertEquals(AutoSanitizeState.FULL, f.state(autoEnabled = true))
        assertTrue(f.adbConfirmed)
        assertEquals(p, f.livePath())
        assertEquals(listOf(AutoStep.ADB_COMMAND, AutoStep.ADB_PROMPT, AutoStep.NOTIFY), f.pathSteps(p))
        assertEquals(AutoStep.NOTIFY, f.nextStep(p))
        // Nothing asks for the service, on either path
        assertEquals(AutoStep.BATTERY, f.copy(notificationsGranted = true).nextStep(AutoCopyPath.SHIZUKU))
        // Declined: nothing cleans, and the prompt is the step to look at
        val declined = f.copy(status = running.copy(logAccessDenied = true, logStreamVerified = false, logStreamRunning = false))
        assertEquals(AutoSanitizeState.NEEDS_SETUP, declined.state(autoEnabled = true))
        assertEquals(AutoStep.ADB_PROMPT, declined.nextStep(p))
        // Set up opens on that step, also when Shizuku is installed but stopped
        assertEquals(p, declined.copy(shizuku = ShizukuManager.State.NOT_RUNNING).livePath())
    }

    @Test
    fun `with the service off, shizuku that was installed leads instead of accessibility`() {
        val stopped = facts(serviceEnabled = false, shizuku = ShizukuManager.State.NOT_RUNNING)
        assertEquals(AutoSanitizeState.NEEDS_SETUP, stopped.state(autoEnabled = true))
        assertEquals(AutoStep.SHIZUKU_START, stopped.nextStep(AutoCopyPath.SHIZUKU))
        // Cleaning by itself: accessibility isn't asked for
        val cleaning = stopped.copy(shizuku = ShizukuManager.State.ACTIVE, shizukuCleaning = true)
        assertEquals(AutoStep.BATTERY, cleaning.nextStep(AutoCopyPath.SHIZUKU))
        assertEquals(AutoStep.ADB_COMMAND, cleaning.nextStep(AutoCopyPath.ADB))
        assertTrue(cleaning.shizukuGrantsLogs)
    }

    @Test
    fun `android 9 needs the service in full, whatever else is granted`() {
        val f = facts(
            serviceEnabled = false, catchesSelectedText = false, overlay = true,
            shizuku = ShizukuManager.State.NOT_RUNNING, status = ClipboardMonitor.Status(logAccessGranted = true)
        )
        assertEquals(DetectionMethod.NONE, f.method)
        for (path in AutoCopyPath.entries) assertEquals(AutoStep.ACCESSIBILITY, f.nextStep(path))
    }

    @Test
    fun `shizuku active and not exempt asks for battery`() {
        val f = facts(shizuku = ShizukuManager.State.ACTIVE)
        for (path in AutoCopyPath.entries) {
            assertEquals(AutoStep.BATTERY, f.nextStep(path))
        }
    }

    @Test
    fun `everything done leaves nothing next`() {
        val f = facts(shizuku = ShizukuManager.State.ACTIVE, exempt = true)
        for (path in AutoCopyPath.entries) {
            assertNull(f.nextStep(path))
            assertTrue(f.nexts(path).isEmpty())
        }
    }

    @Test
    fun `android 9 skips the copy path`() {
        val f = facts(catchesSelectedText = false)
        assertEquals(AutoStep.BATTERY, f.nextStep(AutoCopyPath.SHIZUKU))
        assertNull(f.copy(exempt = true).nextStep(AutoCopyPath.ADB))
    }

    @Test
    fun `live path follows the grant until shizuku is live`() {
        assertEquals(AutoCopyPath.SHIZUKU, facts().livePath())
        assertEquals(AutoCopyPath.ADB, facts(status = ClipboardMonitor.Status(logAccessGranted = true)).livePath())
        assertEquals(
            AutoCopyPath.SHIZUKU,
            facts(shizuku = ShizukuManager.State.ACTIVE, status = ClipboardMonitor.Status(logAccessGranted = true)).livePath()
        )
        assertEquals(
            AutoCopyPath.ADB,
            facts(status = ClipboardMonitor.Status(logAccessGranted = true, logAccessDenied = true)).livePath()
        )
    }

    @Test
    fun `every combination has at most one next step, and it is the one asked for`() {
        val bools = listOf(false, true)
        for (service in bools) for (selected in bools) for (asks in bools) for (exempt in bools)
            for (shizuku in ShizukuManager.State.entries)
                for (granted in bools) for (denied in bools) for (shizukuActive in bools) for (verified in bools)
                    for (silent in bools) for (overlay in bools) for (notifications in bools)
                    for (lite in if (service) listOf(false) else bools) for (path in AutoCopyPath.entries) {
                        val f = facts(
                            serviceEnabled = service,
                            catchesSelectedText = selected,
                            asksForLogs = asks,
                            shizuku = shizuku,
                            status = ClipboardMonitor.Status(
                                serviceConnected = service,
                                logAccessGranted = granted,
                                logAccessDenied = denied,
                                shizukuActive = shizukuActive,
                                logStreamVerified = verified,
                                logsSilent = silent
                            ),
                            exempt = exempt,
                            overlay = overlay,
                            notifications = notifications,
                            lite = lite
                        )
                        val nexts = f.nexts(path)
                        assertTrue("More than one next step for $f on $path: $nexts", nexts.size <= 1)
                        assertEquals("Next step not shown as next for $f on $path", f.nextStep(path), nexts.firstOrNull())
                    }
    }
}
