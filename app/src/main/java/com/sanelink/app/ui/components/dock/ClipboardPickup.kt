package com.sanelink.app.ui.components.dock

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.textclassifier.TextClassifier
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.core.sanitizer.UrlSanitizer
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.service.ClipboardMonitor

/**
 * The dock's clipboard pickup: when SaneLink comes to the front holding a copied link that
 * still has trackers (auto-clean was off, not set up, or missed it), offer to clean it.
 *
 * Everything stays on the device. On Android 12+ the clip's text is only read once the system
 * has classified it as a link, so copying a password or a note never makes SaneLink read it, nor
 * shows Android's "pasted from your clipboard" notice. (Older versions have no classifier and
 * no notice; the text is checked on the device and dropped unless it has a link to clean.)
 * Once a clip is cleaned or dismissed it isn't offered again.
 */
object ClipboardPickup {
    /** The clip (by its timestamp) last cleaned or dismissed. */
    private var settled = -1L

    /** The clip last read and found clean, and the rules that said so: new rules get another look. */
    private var foundClean: Pair<Long, UrlSanitizer>? = null

    /**
     * Checks the clipboard (call with the window focused, or Android 10+ refuses the read) and
     * returns a card for a link cleaning would change, or null.
     */
    suspend fun check(context: Context): DockMessage.ClipboardLink? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val description = try {
            cm.primaryClipDescription
        } catch (_: SecurityException) {
            null
        } ?: return null
        if (ClipboardCleaner.holdsOwnClip(cm) || ClipboardMonitor.guard.isInEchoWindow()) return null
        if (!description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) && !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST)) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        ) return null
        val stamp = description.timestamp
        if (stamp == settled) return null
        val sanitizer = SaneLinkApp.instance.repository.awaitSanitizer()
        if (foundClean == stamp to sanitizer) return null
        // Android 12+ notices every read, so only a clip the system has classified as a link is
        // read; a fresh copy may still be being classified, so it gets one more look
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !looksLikeLink(cm)) return null

        val text = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        } catch (_: SecurityException) {
            null
        }?.trim()
        if (text.isNullOrEmpty() || text.length > 4_000) return null

        val result = sanitizer.sanitize(text)
        if (!result.wasModified || result.cleanText == text) {
            foundClean = stamp to sanitizer
            return null
        }
        return DockMessage.ClipboardLink(
            host = hostOf(text),
            trackers = result.removedParameters.size,
            original = text,
            cleaned = result.cleanText,
            stamp = stamp
        )
    }

    /** The user sent [link]'s card away: that copy isn't offered again. */
    fun dismissed(link: DockMessage.ClipboardLink) {
        settled = link.stamp
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private suspend fun looksLikeLink(cm: ClipboardManager): Boolean {
        repeat(2) { attempt ->
            val description = try {
                cm.primaryClipDescription
            } catch (_: SecurityException) {
                null
            } ?: return false
            when (description.classificationStatus) {
                ClipDescription.CLASSIFICATION_COMPLETE ->
                    return description.getConfidenceScore(TextClassifier.TYPE_URL) >= 0.5f
                ClipDescription.CLASSIFICATION_NOT_COMPLETE -> if (attempt == 0) kotlinx.coroutines.delay(400)
                else -> return false
            }
        }
        return false
    }

    /** Whether the clipboard still holds the copy [link] was made from (by its description's timestamp). */
    fun stillHolds(context: Context, link: DockMessage.ClipboardLink): Boolean {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        val stamp = try {
            cm.primaryClipDescription?.timestamp
        } catch (_: SecurityException) {
            null
        } ?: return false
        return stamp == link.stamp && !ClipboardCleaner.holdsOwnClip(cm)
    }

    /**
     * Cleans [link]: writes the clean link to the clipboard and logs it like any other clean.
     * Returns false, leaving the clipboard alone, when something newer has been copied since.
     */
    suspend fun clean(context: Context, link: DockMessage.ClipboardLink): Boolean {
        settled = link.stamp
        if (!stillHolds(context, link)) return false
        if (!ClipboardCleaner.writeOwnClip(context, link.cleaned)) return false
        val result = SaneLinkApp.instance.repository.awaitSanitizer().sanitize(link.original)
        ClipboardCleaner.recordCleaned(link.original, result, CleanSource.IN_APP)
        return true
    }

    private fun hostOf(text: String): String {
        val url = Regex("""https?://\S+""").find(text)?.value ?: text
        return (Uri.parse(url).host ?: "Link").removePrefix("www.")
    }
}
