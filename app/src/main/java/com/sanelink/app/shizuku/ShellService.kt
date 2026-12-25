package com.sanelink.app.shizuku

import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.sanelink.app.core.clipboard.ClipboardLogParser
import com.sanelink.app.edition.Edition
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Shizuku user service. Shizuku starts this class in its own process running as the shell
 * user (uid 2000) or root, using SaneLink's APK as the classpath.
 *
 * Shell can read every app's log lines without `READ_LOGS` consent prompts, so this process
 * can stream `ClipboardService` logs and ping SaneLink whenever the system refuses to notify
 * SaneLink of a clipboard change, i.e. whenever anything is copied.
 *
 * Shell may also read and write the clipboard from the background, so in clean mode
 * ([ShellCleaner]) this process does the whole job itself, with no accessibility service: it
 * listens for copies, cleans them with SaneLink's rules and writes the clean link back. It only
 * talks to SaneLink over a local binder.
 *
 * No Android Context is available here: keep this class dependency-light.
 */
class ShellService : IShellService.Stub() {

    private val lock = Any()
    private var logcat: Process? = null
    private var callback: IClipboardSignalCallback? = null
    private var deathRecipient: IBinder.DeathRecipient? = null

    init {
        // When this helper exits (Shizuku stopping, unbinding, or the server dying), take the
        // logcat child with it; otherwise it is reparented and keeps running until the next
        // clipboard change. Runs only at exit, so it costs nothing while SaneLink is idle.
        Runtime.getRuntime().addShutdownHook(Thread { stopClipboardWatch() })
    }

    override fun destroy() {
        stopClipboardWatch()
        cleaner.stop()
        exitProcess(0)
    }

    override fun grantPermission(packageName: String, permission: String): Int = try {
        exec("pm", "grant", packageName, permission).also { if (it == 0 && Edition.lite) wake(packageName) }
    } catch (_: Exception) {
        -1
    }

    /**
     * Granting `READ_LOGS` closes SaneLink. Lite has nothing that makes Android start it again,
     * so ask its Shizuku provider for nothing, which does: it can then start its log watcher.
     */
    private fun wake(packageName: String) {
        Thread.sleep(WAKE_DELAY_MS) // Closed a moment after the grant
        exec("content", "query", "--uri", "content://$packageName.shizuku")
    }

    override fun setAppOp(packageName: String, op: String, mode: String): Int = try {
        val result = exec("appops", "set", packageName, op, mode)
        // Android saves app ops lazily (about 30 minutes later); save now, so a crash or a forced
        // reboot can't undo the grant
        if (result == 0) exec("appops", "write-settings")
        result
    } catch (_: Exception) {
        -1
    }

    private fun exec(vararg command: String): Int = ProcessBuilder(*command)
        .redirectErrorStream(true)
        .start()
        .also { it.inputStream.readBytes() }
        .waitFor()

    override fun startClipboardWatch(packageName: String, cb: IClipboardSignalCallback): Boolean {
        stopClipboardWatch()
        val process = try {
            ProcessBuilder(ClipboardLogParser.buildLogcatCommand(System.currentTimeMillis()))
                .redirectErrorStream(true)
                .start()
        } catch (_: Exception) {
            return false
        }

        // If SaneLink dies, stop streaming.
        val recipient = IBinder.DeathRecipient { stopClipboardWatch() }
        try {
            cb.asBinder().linkToDeath(recipient, 0)
        } catch (_: RemoteException) {
            process.destroy()
            return false
        }

        synchronized(lock) {
            logcat = process
            callback = cb
            deathRecipient = recipient
        }

        Thread({
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (ClipboardLogParser.isClipboardDenialFor(line, packageName)) {
                            try {
                                cb.onClipboardChanged()
                            } catch (_: RemoteException) {
                                break
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Stream closed
            } finally {
                val unexpected = synchronized(lock) {
                    if (logcat === process) {
                        logcat = null
                        true
                    } else {
                        false // stopped on purpose
                    }
                }
                if (unexpected) {
                    try {
                        cb.onWatchStopped()
                    } catch (_: RemoteException) {
                    }
                }
            }
        }, "SaneLink-shizuku-logcat").apply {
            isDaemon = true
            start()
        }
        return true
    }

    override fun stopClipboardWatch() {
        val process: Process?
        val cb: IClipboardSignalCallback?
        val recipient: IBinder.DeathRecipient?
        synchronized(lock) {
            process = logcat
            cb = callback
            recipient = deathRecipient
            logcat = null
            callback = null
            deathRecipient = null
        }
        if (cb != null && recipient != null) {
            try {
                cb.asBinder().unlinkToDeath(recipient, 0)
            } catch (_: Exception) {
            }
        }
        try {
            process?.destroy()
        } catch (_: Exception) {
        }
    }

    private companion object {
        const val TAG = "SaneLinkShell"
        const val WAKE_DELAY_MS = 1_500L
    }

    // ---- Clean mode -------------------------------------------------------------------------

    private val cleaner = ShellCleaner()

    override fun startCleaning(rulesJson: String, enabled: Boolean, callback: IShellCleanCallback?): Boolean {
        return try {
            cleaner.setRules(rulesJson)
            cleaner.enabled = enabled
            cleaner.callback = callback
            cleaner.start().also { if (!it) Log.w(TAG, "Clipboard listener refused") }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to start clean mode", t)
            false
        }
    }

    override fun updateCleaning(rulesJson: String, enabled: Boolean) {
        try {
            cleaner.setRules(rulesJson)
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read new rules; keeping the previous ones", t)
        }
        cleaner.enabled = enabled
    }

    override fun drainCleaned(): String = cleaner.drain()
}
