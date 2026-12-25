package com.sanelink.app

import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.util.trackersLabel
import com.sanelink.app.service.ClipboardCleaner
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * "Clean Link" in the text-selection menu. Replaces the selection in editable fields, or
 * copies the clean text for read-only text.
 */
class ProcessTextActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val selectedText = intent
            ?.takeIf { it.action == Intent.ACTION_PROCESS_TEXT }
            ?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            ?.toString()
        if (selectedText.isNullOrBlank()) {
            finish()
            return
        }
        val isReadOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

        lifecycleScope.launch {
            try {
                handle(selectedText, isReadOnly)
            } finally {
                finish()
            }
        }
    }

    private suspend fun handle(selectedText: String, isReadOnly: Boolean) {
        val result = SaneLinkApp.instance.repository.awaitSanitizer().sanitize(selectedText)

        if (!isReadOnly) {
            // Only replace the selection when something changed, so formatting isn't lost
            if (result.wasModified) {
                setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result.cleanText))
            }
        } else {
            ClipboardCleaner.writeOwnClip(this, result.cleanText)
        }

        val count = result.removedParameters.size
        val removed = if (count > 0) " (Removed ${trackersLabel(count)})" else ""
        val msg = when {
            result.wasModified && !isReadOnly -> "Link cleaned in place!$removed"
            result.wasModified -> "Cleaned & copied!$removed"
            !isReadOnly -> "Link is already clean!"
            else -> "Link is already clean! Copied to clipboard."
        }
        ClipboardCleaner.finishRequestedClean(this, selectedText, result, CleanSource.TEXT_SELECTION, msg)
    }
}
