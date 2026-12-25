package com.sanelink.app.ui.screens

import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.AutoStepState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The setup page's steps in the lite build: no accessibility service, device logs need the overlay too. */
class LiteAutoSanitizeStepsTest {

    private fun lite(
        shizuku: ShizukuManager.State = ShizukuManager.State.NOT_INSTALLED,
        status: ClipboardMonitor.Status = ClipboardMonitor.Status(),
        overlay: Boolean = false,
        notifications: Boolean = false,
        cleaning: Boolean = false,
        exempt: Boolean = false,
        asksForLogs: Boolean = true
    ) = AutoSetupFacts(
        serviceEnabled = false,
        catchesSelectedText = true,
        asksForLogs = asksForLogs,
        shizuku = shizuku,
        status = status,
        exempt = exempt,
        shizukuCleaning = cleaning,
        lite = true,
        overlayGranted = overlay,
        notificationsGranted = notifications
    )

    private val granted = ClipboardMonitor.Status(logAccessGranted = true, serviceConnected = true)

    @Test
    fun `never asks for accessibility`() {
        for (path in AutoCopyPath.entries) {
            assertTrue(AutoStep.ACCESSIBILITY != lite().nextStep(path))
        }
        assertEquals(AutoStep.SHIZUKU_INSTALL, lite().nextStep(AutoCopyPath.SHIZUKU))
    }

    @Test
    fun `device logs without the overlay grant aren't ready`() {
        val f = lite(status = granted)
        assertFalse(f.adbLive)
        assertFalse(f.isDone(AutoStep.ADB_COMMAND))
        assertEquals(AutoStep.ADB_COMMAND, f.nextStep(AutoCopyPath.ADB))
        assertEquals(AutoStepState.LATER, f.stateOf(AutoStep.ADB_PROMPT, AutoCopyPath.ADB))
    }

    @Test
    fun `granted logs and overlay wait for android's prompt`() {
        val f = lite(status = granted.copy(logStreamRunning = true), overlay = true)
        assertTrue(f.adbLive)
        assertFalse(f.adbConfirmed)
        assertEquals(AutoStep.ADB_PROMPT, f.nextStep(AutoCopyPath.ADB))
    }

    @Test
    fun `a shizuku signal alone doesn't confirm device logs`() {
        // The watch's signal sets "verified" too, but Android approves SaneLink's own reader separately
        val f = lite(status = granted.copy(logStreamVerified = true, logStreamRunning = false), overlay = true)
        assertFalse(f.adbConfirmed)
    }

    @Test
    fun `a stopped watcher doesn't count as confirmed`() {
        // Full counts a bare grant as confirmed with no host running; lite's host is its own service
        val f = lite(status = granted.copy(serviceConnected = false), overlay = true)
        assertFalse(f.adbConfirmed)
    }

    @Test
    fun `confirmed device logs ask for notifications before battery`() {
        val f = lite(status = granted.copy(logStreamVerified = true, logStreamRunning = true), overlay = true)
        assertTrue(f.adbConfirmed)
        assertEquals(AutoStep.NOTIFY, f.nextStep(AutoCopyPath.ADB))
        assertEquals(AutoStep.BATTERY, f.copy(notificationsGranted = true).nextStep(AutoCopyPath.ADB))
        assertNull(f.copy(notificationsGranted = true, exempt = true).nextStep(AutoCopyPath.ADB))
    }

    @Test
    fun `the device logs path lists notifications only where android asks`() {
        assertEquals(
            listOf(AutoStep.ADB_COMMAND, AutoStep.ADB_PROMPT, AutoStep.NOTIFY),
            lite().pathSteps(AutoCopyPath.ADB)
        )
        assertEquals(listOf(AutoStep.ADB_COMMAND), lite(asksForLogs = false).pathSteps(AutoCopyPath.ADB))
    }

    @Test
    fun `shizuku cleaning needs nothing more`() {
        val f = lite(shizuku = ShizukuManager.State.ACTIVE, cleaning = true, exempt = true)
        assertNull(f.nextStep(AutoCopyPath.SHIZUKU))
    }

    @Test
    fun `shizuku grants device logs unless this phone refused it`() {
        val f = lite(shizuku = ShizukuManager.State.ACTIVE, cleaning = true)
        assertTrue(f.shizukuGrantsLogs)
        assertFalse(f.copy(logsRefused = true).shizukuGrantsLogs)
        assertFalse(lite().shizukuGrantsLogs)
        assertFalse(f.copy(lite = false).shizukuGrantsLogs)
    }

    @Test
    fun `with shizuku cleaning, the device logs path leads with its own steps`() {
        val f = lite(shizuku = ShizukuManager.State.ACTIVE, cleaning = true, status = granted)
        assertEquals(AutoStep.ADB_COMMAND, f.nextStep(AutoCopyPath.ADB))
        // Granted: Android can't ask until Shizuku stops, so the prompt waits and notifications are next
        val ready = f.copy(overlayGranted = true)
        assertEquals(AutoStepState.LATER, ready.stateOf(AutoStep.ADB_PROMPT, AutoCopyPath.ADB))
        assertEquals(AutoStep.NOTIFY, ready.nextStep(AutoCopyPath.ADB))
        assertEquals(AutoStep.BATTERY, ready.copy(notificationsGranted = true).nextStep(AutoCopyPath.ADB))
    }

    @Test
    fun `logs that stopped reaching sanelink or a blocked reader undo the confirmation`() {
        val working = lite(status = granted.copy(logStreamVerified = true, logStreamRunning = true), overlay = true)
        assertTrue(working.adbConfirmed)
        val broken = mapOf(
            LogTrouble.SILENT to working.status.copy(logsSilent = true),
            LogTrouble.BLOCKED to working.status.copy(readerBlocked = true)
        )
        for ((trouble, status) in broken) {
            val f = working.copy(status = status)
            assertEquals(trouble, f.logTrouble)
            assertFalse(f.adbConfirmed)
            // The prompt step is where it's explained and fixed, so it's the step to look at
            assertEquals(AutoStep.ADB_PROMPT, f.nextStep(AutoCopyPath.ADB))
        }
    }

    @Test
    fun `lite is on or needs setup, never partly on`() {
        val logs = lite(status = granted, overlay = true)
        assertEquals(DetectionMethod.ADB, logs.method)
        assertEquals(AutoSanitizeState.FULL, logs.state(autoEnabled = true))
        val waiting = listOf(
            lite(),
            lite(status = granted),
            // Connected but not cleaning yet
            lite(shizuku = ShizukuManager.State.ACTIVE),
            logs.copy(status = logs.status.copy(logsSilent = true)),
            // Blocked before device logs were set up: that comes first
            lite(status = ClipboardMonitor.Status(readerBlocked = true))
        )
        for (f in waiting) {
            assertEquals(DetectionMethod.NONE, f.method)
            assertEquals(AutoSanitizeState.NEEDS_SETUP, f.state(autoEnabled = true))
        }
        val blocked = logs.copy(status = logs.status.copy(readerBlocked = true))
        assertEquals(DetectionMethod.BLOCKED, blocked.method)
        assertEquals(AutoSanitizeState.BLOCKED, blocked.state(autoEnabled = true))
        assertEquals(DetectionMethod.SHIZUKU, lite(cleaning = true).method)
        assertEquals(DetectionMethod.DIRECT, lite().copy(catchesSelectedText = false).method)
    }

    @Test
    fun `full keeps its own rules`() {
        val full = lite().copy(lite = false)
        assertEquals(AutoStep.ACCESSIBILITY, full.nextStep(AutoCopyPath.SHIZUKU))
        // Full needs no overlay for device logs
        assertTrue(full.copy(serviceEnabled = true, status = granted).isDone(AutoStep.ADB_COMMAND))
        assertEquals(listOf(AutoStep.ADB_COMMAND, AutoStep.ADB_PROMPT), full.pathSteps(AutoCopyPath.ADB))
    }
}
