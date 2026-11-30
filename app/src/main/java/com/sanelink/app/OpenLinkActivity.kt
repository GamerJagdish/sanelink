package com.sanelink.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.trackersLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * "Open with SaneLink": cleans a web link, then opens the clean link in the user's browser.
 *
 * Handling web links also makes SaneLink visible to every app that looks for browsers
 * (Android 11+ grants visibility per app, not per feature), which is what lets "Clean Link"
 * appear in those apps' text-selection menus.
 */
class OpenLinkActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
        if (link.isNullOrBlank()) {
            finish()
            return
        }

        lifecycleScope.launch {
            try {
                handle(link)
            } finally {
                finish()
            }
        }
    }

    private suspend fun handle(link: String) {
        val app = SaneLinkApp.instance
        val result = app.repository.awaitSanitizer().sanitize(link)
        val target = if (result.wasModified) result.cleanText else link

        val opened = openInBrowser(target)
        if (!opened) {
            // No browser to hand off to: keep the clean link so it isn't lost
            ClipboardCleaner.writeOwnClip(this, target)
            Toast.makeText(applicationContext, "No browser found. Clean link copied.", Toast.LENGTH_LONG).show()
        }

        // Counts either way: with no browser the clean link was still copied
        if (result.wasModified) ClipboardCleaner.recordCleaned(link, result, CleanSource.OPENED)
        performClickHapticIfEnabled()
        if (!opened) return

        if (result.wasModified && app.preferences.showToastEnabled.first()) {
            val count = result.removedParameters.size
            val msg = if (count > 0) "Opened clean link (Removed ${trackersLabel(count)})" else "Opened clean link"
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens [url] in a browser other than SaneLink: the default browser if it isn't SaneLink,
     * otherwise the first other app that can open it.
     */
    private fun openInBrowser(url: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        val browser = pickBrowser(view) ?: return false
        return try {
            startActivity(view.setPackage(browser).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun pickBrowser(view: Intent): String? {
        val own = packageName
        val default = packageManager.resolveActivity(view, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        // "android" is the system chooser, returned when no default is set
        if (default != null && default != own && default != "android") return default
        return packageManager.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
            .firstOrNull { it != own }
    }
}
