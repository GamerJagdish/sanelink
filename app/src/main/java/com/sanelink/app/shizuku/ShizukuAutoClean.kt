package com.sanelink.app.shizuku

import android.content.Context
import android.widget.Toast
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.core.model.SanitizerResult
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.trackersLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/**
 * Automatic cleaning through Shizuku alone: whenever Shizuku is running and allowed, the
 * shell process cleans every copied link itself ([ShellCleaner]), so the accessibility service
 * isn't needed. This keeps its rules in step with SaneLink's (custom rules, patches, rules
 * switched off, pause) and records what it cleaned in the stats and Recent links.
 */
object ShizukuAutoClean {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var rulesJson: String? = null

    /** Called once from [SaneLinkApp.onCreate]. */
    fun start(context: Context) {
        val app = SaneLinkApp.instance
        val appContext = context.applicationContext
        scope.launch {
            combine(
                app.repository.clearUrlsData,
                app.repository.customRules,
                app.repository.disabledProviderIds,
                app.preferences.autoSanitizeEnabled
            ) { data, custom, disabled, enabled -> ShellRules(data, custom, disabled) to enabled }
                .distinctUntilChanged()
                .collect { (rules, enabled) ->
                    if (rules.data.providers.isEmpty()) return@collect // not loaded yet
                    rulesJson = shellJson.encodeToString(rules)
                    if (ShizukuManager.cleaning.value) {
                        ShizukuManager.updateCleaning(enabled)
                    } else {
                        ShizukuManager.startCleaning(
                            rules = { rulesJson },
                            enabled = enabled,
                            onCleanedLink = { json -> onCleaned(appContext, json) }
                        )
                    }
                }
        }
    }

    private fun onCleaned(context: Context, json: String) {
        val event = try {
            shellJson.decodeFromString<ShellCleanEvent>(json)
        } catch (_: Exception) {
            return
        }
        // So the accessibility path (if it's on too) never treats this write as a new copy
        ClipboardMonitor.guard.recordOwnWrite(event.clean)
        scope.launch {
            val result = SanitizerResult(event.clean, event.removed, wasModified = true)
            ClipboardCleaner.recordCleaned(event.original, result, CleanSource.AUTO, at = event.at)
            // Feedback only for links cleaned just now, not for ones caught up on later
            if (System.currentTimeMillis() - event.at > FRESH_MS) return@launch
            context.performClickHapticIfEnabled()
            if (SaneLinkApp.instance.preferences.showToastEnabled.first()) {
                val n = event.removed.size
                val msg = if (n > 0) "SaneLink: removed ${trackersLabel(n)}" else "SaneLink: clean link copied"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private const val FRESH_MS = 5_000L
}
