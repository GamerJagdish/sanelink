package com.sanelink.app.service

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * What the activities that clean one [text] from another app and go away have in common (share,
 * "Clean Link", "Open with SaneLink"): close at once when there is no text, or when [work] is done.
 */
internal fun ComponentActivity.cleanAndClose(text: String?, work: suspend (String) -> Unit) {
    if (text.isNullOrBlank()) {
        finish()
        return
    }
    lifecycleScope.launch {
        try {
            work(text)
        } finally {
            finish()
        }
    }
}
