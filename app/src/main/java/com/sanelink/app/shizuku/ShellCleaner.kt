package com.sanelink.app.shizuku

import android.content.ClipDescription
import android.os.Build
import android.os.RemoteException
import com.sanelink.app.core.clipboard.ClipboardLoopGuard
import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.sanitizer.UrlSanitizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors

/** Everything the shell process needs to clean exactly like SaneLink: the merged rules. */
@Serializable
data class ShellRules(
    val data: ClearUrlsData,
    val custom: List<CustomRule> = emptyList(),
    val disabled: Set<String> = emptySet()
)

/** One link the shell process cleaned. */
@Serializable
data class ShellCleanEvent(
    val original: String,
    val clean: String,
    val removed: List<String>,
    val at: Long
)

internal val shellJson = Json { ignoreUnknownKeys = true }

/**
 * Clean mode, inside the Shizuku shell process: listens to the clipboard, reads each new clip,
 * cleans it with SaneLink's own [UrlSanitizer] and writes the clean text back. Shell may read
 * the clipboard from the background, so no accessibility service and no focus trick is needed,
 * and it keeps working while SaneLink's own process is gone. Cleaned links go to SaneLink when
 * it is connected, and otherwise wait in a small queue it drains on its next connection.
 */
internal class ShellCleaner {

    @Volatile private var sanitizer = UrlSanitizer()
    @Volatile var enabled = true
    @Volatile var callback: IShellCleanCallback? = null

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "SaneLink-shell-clean").apply { isDaemon = true } }
    private val queue = ArrayDeque<String>()
    private var stopListening: (() -> Unit)? = null
    /** Skips the text this cleaner wrote and repeated reports of one change, like the app side. */
    private val guard = ClipboardLoopGuard()

    fun setRules(rulesJson: String) {
        val rules = shellJson.decodeFromString<ShellRules>(rulesJson)
        sanitizer = UrlSanitizer(rules.data, rules.custom, rules.disabled)
        guard.resetSeen()
    }

    fun start(): Boolean {
        if (stopListening != null) return true
        stopListening = ShellClipboard.listen { worker.execute { onClipChanged() } }
        return stopListening != null
    }

    fun stop() {
        stopListening?.invoke()
        stopListening = null
    }

    val isRunning: Boolean get() = stopListening != null

    fun drain(): String = synchronized(queue) {
        val all = queue.toList()
        queue.clear()
        "[" + all.joinToString(",") + "]"
    }

    private fun onClipChanged() {
        if (!enabled) return
        // SaneLink's own writes (its copy buttons, and this cleaner) carry its label: skip them
        // without reading, so they never cause an access notice
        if (ShellClipboard.readLabel()?.toString() == CLIP_LABEL) return
        val clip = ShellClipboard.readClip() ?: return
        if (clip.itemCount == 0) return
        // Never touch what the source app marked sensitive (passwords, one-time codes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        ) return
        val item = clip.getItemAt(0)
        val text = (item.text ?: item.uri?.toString())?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (!guard.shouldProcess(text)) return

        val result = try {
            sanitizer.sanitize(text)
        } catch (_: Throwable) {
            return
        }
        if (!result.wasModified || result.cleanText == text) return
        // Also moves the seen text on, so copying the same tracking link again is cleaned again
        guard.recordOwnWrite(result.cleanText)
        if (!ShellClipboard.writeText(CLIP_LABEL, result.cleanText)) return

        val event = shellJson.encodeToString(
            ShellCleanEvent(text, result.cleanText, result.removedParameters, System.currentTimeMillis())
        )
        val cb = callback
        if (cb != null) {
            try {
                cb.onCleaned(event)
                return
            } catch (_: RemoteException) {
                callback = null // SaneLink went away: keep it for later
            }
        }
        synchronized(queue) {
            queue.addLast(event)
            while (queue.size > MAX_QUEUED) queue.removeFirst()
        }
    }

    companion object {
        /** The same label SaneLink's own clipboard writes use. */
        const val CLIP_LABEL = "SaneLink"
        private const val MAX_QUEUED = 100
    }
}
