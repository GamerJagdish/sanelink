package com.sanelink.app.data.preferences

import kotlinx.coroutines.flow.first
import com.sanelink.app.core.backup.BackupCodec
import com.sanelink.app.core.backup.BackupSettings
import com.sanelink.app.core.backup.SaneLinkBackup
import com.sanelink.app.core.history.RecentLinks
import com.sanelink.app.core.history.RecentLink
import androidx.datastore.preferences.core.intPreferencesKey
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.SanitizationStats
import com.sanelink.app.core.model.UserPatch
import com.sanelink.app.core.model.withDistinctIds
import com.sanelink.app.core.sanitizer.BuiltInSwitches
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// A damaged file fails every read, which would crash every launch: start over with an empty one
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sanelink_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class AppPreferences(
    private val context: Context,
    /** Lives as long as the app, which creates one instance; it shares the recent links. */
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        val KEY_AUTO_SANITIZE = booleanPreferencesKey("auto_sanitize_enabled")
        val KEY_HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val KEY_SHOW_TOAST = booleanPreferencesKey("show_toast_enabled")
        val KEY_DISABLED_PROVIDERS = stringSetPreferencesKey("disabled_provider_ids")
        val KEY_DISABLED_BEFORE_ALL_OFF = stringSetPreferencesKey("disabled_before_all_off")
        val KEY_CUSTOM_RULES = stringPreferencesKey("custom_rules_json")
        val KEY_USER_PATCHES = stringPreferencesKey("user_patches_json")
        val KEY_TOTAL_CLEANED = longPreferencesKey("total_links_cleaned")
        val KEY_TOTAL_TRACKERS = longPreferencesKey("total_trackers_removed")
        val KEY_RECENT_LINKS = stringPreferencesKey("recent_links_json")
        val KEY_HISTORY_LIMIT = intPreferencesKey("recent_links_limit")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    // Custom rules and user patches are stored as JSON strings. Unreadable JSON counts as empty.
    // SaneLink 1.6 and older could store a backup's repeated rule ids, which crashes the list.
    private fun decodeCustomRules(raw: String?): List<CustomRule> =
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<CustomRule>>(raw) }.getOrDefault(emptyList()).withDistinctIds()

    private fun decodeUserPatches(raw: String?): Map<String, UserPatch> =
        if (raw.isNullOrBlank()) emptyMap()
        else runCatching { json.decodeFromString<Map<String, UserPatch>>(raw) }.getOrDefault(emptyMap())

    private suspend fun editCustomRules(change: (MutableList<CustomRule>) -> Unit) {
        context.dataStore.edit { prefs ->
            val rules = decodeCustomRules(prefs[KEY_CUSTOM_RULES]).toMutableList()
            change(rules)
            prefs[KEY_CUSTOM_RULES] = json.encodeToString(rules)
        }
    }

    private fun decodeRecentLinks(raw: String?): List<RecentLink> =
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<RecentLink>>(raw) }.getOrDefault(emptyList())

    private suspend fun editRecentLinks(change: (List<RecentLink>, Int) -> List<RecentLink>) {
        context.dataStore.edit { prefs ->
            val limit = prefs[KEY_HISTORY_LIMIT] ?: RecentLinks.DEFAULT_LIMIT
            prefs.putRecentLinks(change(decodeRecentLinks(prefs[KEY_RECENT_LINKS]), limit))
        }
    }

    private fun MutablePreferences.putRecentLinks(links: List<RecentLink>) {
        if (links.isEmpty()) remove(KEY_RECENT_LINKS)
        else this[KEY_RECENT_LINKS] = json.encodeToString(links)
    }

    /** Stores how many recent links to keep, and trims the log to it right away. */
    private fun MutablePreferences.putHistoryLimit(limit: Int) {
        this[KEY_HISTORY_LIMIT] = limit
        putRecentLinks(RecentLinks.trim(decodeRecentLinks(this[KEY_RECENT_LINKS]), limit))
    }

    private suspend fun editUserPatches(change: (MutableMap<String, UserPatch>) -> Unit) {
        context.dataStore.edit { prefs ->
            val patches = decodeUserPatches(prefs[KEY_USER_PATCHES]).toMutableMap()
            change(patches)
            prefs[KEY_USER_PATCHES] = json.encodeToString(patches)
        }
    }

    val autoSanitizeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTO_SANITIZE] ?: true
    }

    val hapticFeedbackEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_HAPTIC_FEEDBACK] ?: true
    }

    val showToastEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_SHOW_TOAST] ?: true
    }

    // DataStore emits after an edit to any key. The rule flows skip the ones that leave theirs
    // unchanged, so a cleaned link's stats and history edits don't rebuild every rule.
    val disabledProviderIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_DISABLED_PROVIDERS] ?: emptySet()
    }.distinctUntilChanged()

    val customRules: Flow<List<CustomRule>> = context.dataStore.data.map { it[KEY_CUSTOM_RULES] }
        .distinctUntilChanged()
        .map(::decodeCustomRules)

    val userPatches: Flow<Map<String, UserPatch>> = context.dataStore.data.map { it[KEY_USER_PATCHES] }
        .distinctUntilChanged()
        .map(::decodeUserPatches)

    /**
     * Recently cleaned links, newest first. Stored only on this device.
     *
     * Decoded once per change, off the main thread, and shared: Home, Rules and Settings all
     * show it at once, and a long history (Keep all) takes milliseconds to decode. The last
     * list is dropped once nothing has watched for 5 s, so a link cleaned meanwhile (share
     * sheet, tile) never shows up late on a stale list.
     */
    val recentLinks: Flow<List<RecentLink>> = context.dataStore.data.map { it[KEY_RECENT_LINKS] }
        .distinctUntilChanged()
        .map(::decodeRecentLinks)
        .flowOn(Dispatchers.Default)
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    /** How many recent links to keep: [RecentLinks.OFF], a number, or [RecentLinks.UNLIMITED]. */
    val historyLimit: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_HISTORY_LIMIT] ?: RecentLinks.DEFAULT_LIMIT
    }

    val stats: Flow<SanitizationStats> = context.dataStore.data.map { prefs ->
        SanitizationStats(
            linksCleaned = prefs[KEY_TOTAL_CLEANED] ?: 0L,
            trackersRemoved = prefs[KEY_TOTAL_TRACKERS] ?: 0L
        )
    }

    /**
     * Whether the welcome guide should open on launch. Until it has been finished or skipped,
     * it only shows on a fresh install: someone updating who has already cleaned links
     * clearly knows the app.
     */
    val onboardingNeeded: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val done = prefs[KEY_ONBOARDING_DONE]
        done?.not() ?: ((prefs[KEY_TOTAL_CLEANED] ?: 0L) == 0L)
    }

    suspend fun setOnboardingDone() {
        context.dataStore.edit { it[KEY_ONBOARDING_DONE] = true }
    }

    suspend fun setAutoSanitize(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_SANITIZE] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[KEY_HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setShowToast(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_TOAST] = enabled }
    }

    private suspend fun editBuiltInSwitches(change: (BuiltInSwitches) -> BuiltInSwitches) {
        context.dataStore.edit { prefs ->
            val switches = change(
                BuiltInSwitches(prefs[KEY_DISABLED_PROVIDERS] ?: emptySet(), prefs[KEY_DISABLED_BEFORE_ALL_OFF])
            )
            prefs[KEY_DISABLED_PROVIDERS] = switches.disabled
            if (switches.beforeAllOff == null) prefs.remove(KEY_DISABLED_BEFORE_ALL_OFF)
            else prefs[KEY_DISABLED_BEFORE_ALL_OFF] = switches.beforeAllOff
        }
    }

    suspend fun setProviderEnabled(providerId: String, enabled: Boolean) =
        editBuiltInSwitches { it.withRule(providerId, enabled) }

    /**
     * Turns every built-in rule off, remembering which ones were already off, so turning them
     * back on with [turnAllProvidersOn] restores exactly that (even after a restart). Returns
     * what it replaced, for [restoreProviders], or null when they were all off already.
     */
    suspend fun turnAllProvidersOff(allProviderIds: Set<String>): BuiltInSwitches? {
        var replaced: BuiltInSwitches? = null
        editBuiltInSwitches { before ->
            before.allOff(allProviderIds).also { after -> replaced = before.takeIf { it != after } }
        }
        return replaced
    }

    /**
     * Undoes [turnAllProvidersOff]: the rules that were off before stay off; with no memory, all
     * go on. Returns how many stay off.
     */
    suspend fun turnAllProvidersOn(validProviderIds: Set<String>): Int {
        var stillOff = 0
        editBuiltInSwitches { before -> before.allOn(validProviderIds).also { stillOff = it.disabled.size } }
        return stillOff
    }

    /** Puts back exactly this setup: Undo for one [turnAllProvidersOff], with what it returned. */
    suspend fun restoreProviders(switches: BuiltInSwitches) = editBuiltInSwitches { switches }

    suspend fun saveCustomRule(rule: CustomRule) = editCustomRules { rules ->
        val index = rules.indexOfFirst { it.id == rule.id }
        if (index >= 0) rules[index] = rule else rules.add(0, rule)
    }

    suspend fun deleteCustomRule(ruleId: String) = editCustomRules { rules ->
        rules.removeAll { it.id == ruleId }
    }

    /** Puts a deleted rule back where it was (Undo). */
    suspend fun restoreCustomRule(rule: CustomRule, index: Int) = editCustomRules { rules ->
        if (rules.none { it.id == rule.id }) rules.add(index.coerceIn(0, rules.size), rule)
    }

    suspend fun toggleCustomRule(ruleId: String, enabled: Boolean) = editCustomRules { rules ->
        val index = rules.indexOfFirst { it.id == ruleId }
        if (index >= 0) rules[index] = rules[index].copy(isEnabled = enabled)
    }

    suspend fun recordSanitization(trackersRemovedCount: Int) {
        context.dataStore.edit { prefs ->
            val currentCleaned = prefs[KEY_TOTAL_CLEANED] ?: 0L
            val currentTrackers = prefs[KEY_TOTAL_TRACKERS] ?: 0L
            prefs[KEY_TOTAL_CLEANED] = currentCleaned + 1
            prefs[KEY_TOTAL_TRACKERS] = currentTrackers + trackersRemovedCount
        }
    }

    suspend fun saveUserPatch(patch: UserPatch) = editUserPatches { patches ->
        patches[patch.providerId] = patch
    }

    suspend fun deleteUserPatch(providerId: String) = editUserPatches { patches ->
        patches.remove(providerId)
    }

    suspend fun addRecentLink(entry: RecentLink) = editRecentLinks { links, limit ->
        RecentLinks.add(links, entry, limit)
    }

    suspend fun deleteRecentLink(id: String) = editRecentLinks { links, _ ->
        links.filterNot { it.id == id }
    }

    /** Undo for [deleteRecentLink]: puts [link] back in timestamp order (see [RecentLinks.restore]). */
    suspend fun restoreRecentLink(link: RecentLink) = editRecentLinks { links, limit ->
        RecentLinks.restore(links, link, limit)
    }

    suspend fun clearRecentLinks() = editRecentLinks { _, _ -> emptyList() }

    /** Removes every link in [ids] at once (clearing one site's links). */
    suspend fun deleteRecentLinks(ids: Set<String>) = editRecentLinks { links, _ ->
        links.filterNot { it.id in ids }
    }

    /** Changes how many links are kept; lowering it (or turning it off) trims the log right away. */
    suspend fun setHistoryLimit(limit: Int) {
        context.dataStore.edit { it.putHistoryLimit(limit) }
    }

    /** Snapshot of the user's setup for export (the recent links log is not included). */
    suspend fun exportBackup(): SaneLinkBackup = backupOf(context.dataStore.data.first())

    private fun backupOf(prefs: Preferences) = SaneLinkBackup(
        exportedAt = System.currentTimeMillis(),
        customRules = decodeCustomRules(prefs[KEY_CUSTOM_RULES]),
        userPatches = decodeUserPatches(prefs[KEY_USER_PATCHES]),
        disabledProviders = prefs[KEY_DISABLED_PROVIDERS] ?: emptySet(),
        settings = BackupSettings(
            autoSanitize = prefs[KEY_AUTO_SANITIZE] ?: true,
            hapticFeedback = prefs[KEY_HAPTIC_FEEDBACK] ?: true,
            showToast = prefs[KEY_SHOW_TOAST] ?: true,
            historyLimit = prefs[KEY_HISTORY_LIMIT] ?: RecentLinks.DEFAULT_LIMIT
        )
    )

    /** Applies an imported backup in one write, merged with the current setup or replacing it. */
    suspend fun importBackup(incoming: SaneLinkBackup, replace: Boolean) {
        context.dataStore.edit { prefs ->
            // Read in here, so a change made just before the import isn't written over
            val result = BackupCodec.combine(backupOf(prefs), incoming, replace)
            prefs[KEY_CUSTOM_RULES] = json.encodeToString(result.customRules)
            prefs[KEY_USER_PATCHES] = json.encodeToString(result.userPatches)
            prefs[KEY_DISABLED_PROVIDERS] = result.disabledProviders
            val memory = BackupCodec.allOffMemoryAfterImport(prefs[KEY_DISABLED_BEFORE_ALL_OFF], incoming, replace)
            if (memory == null) prefs.remove(KEY_DISABLED_BEFORE_ALL_OFF)
            else prefs[KEY_DISABLED_BEFORE_ALL_OFF] = memory
            prefs[KEY_AUTO_SANITIZE] = result.settings.autoSanitize
            prefs[KEY_HAPTIC_FEEDBACK] = result.settings.hapticFeedback
            prefs[KEY_SHOW_TOAST] = result.settings.showToast
            prefs.putHistoryLimit(result.settings.historyLimit)
        }
    }
}
