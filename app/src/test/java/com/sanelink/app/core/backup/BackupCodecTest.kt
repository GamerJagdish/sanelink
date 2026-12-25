package com.sanelink.app.core.backup

import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.UserPatch
import com.sanelink.app.core.model.withDistinctIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private val reddit = CustomRule(id = "r", name = "Reddit", urlPattern = "^https?://reddit\\.com", matchDomain = "reddit.com", swapToDomain = "redlib.catsarch.com")
    private val x = CustomRule(id = "x", name = "X", urlPattern = "^https?://x\\.com", stripParameters = listOf("s", "t"))
    private val igPatch = UserPatch(providerId = "instagram", addedRules = listOf("abcd"), frontendSwaps = listOf(DomainSwap("instagram.com", "ddinstagram.com")))

    private val full = SaneLinkBackup(
        exportedAt = 123,
        customRules = listOf(reddit, x),
        userPatches = mapOf("instagram" to igPatch),
        disabledProviders = setOf("google"),
        settings = BackupSettings(autoSanitize = false, hapticFeedback = false, showToast = true, historyLimit = 50)
    )

    @Test
    fun `round trip keeps everything`() {
        val result = BackupCodec.decode(BackupCodec.encode(full))
        assertEquals(BackupParseResult.Success(full), result)
    }

    @Test
    fun `rejects text that isn't a backup`() {
        assertTrue(BackupCodec.decode("") is BackupParseResult.Error)
        assertTrue(BackupCodec.decode("https://example.com") is BackupParseResult.Error)
        assertTrue(BackupCodec.decode("""{"format":"something-else","version":1}""") is BackupParseResult.Error)
        assertTrue(BackupCodec.decode("""{"format":"sanelink-backup","version":99}""") is BackupParseResult.Error)
        // Some other JSON, which "Replace all" would turn into an empty setup
        assertTrue(BackupCodec.decode("{}") is BackupParseResult.Error)
        assertTrue(BackupCodec.decode("""{"name":"demo","version":1}""") is BackupParseResult.Error)
        // Cut off while copying
        assertTrue(BackupCodec.decode(BackupCodec.encode(full).dropLast(20)) is BackupParseResult.Error)
    }

    /** What every release from 1.0.0 to 1.6.0 wrote. */
    @Test
    fun `reads a backup from an older SaneLink`() {
        val text = """
            {
                "format": "sanelink-backup",
                "version": 1,
                "exportedAt": 1750000000000,
                "customRules": [
                    {
                        "id": "b5c2",
                        "name": "Reddit",
                        "urlPattern": "^https?://reddit\\.com",
                        "stripParameters": ["rdt"],
                        "rewritePattern": null,
                        "rewriteReplacement": null,
                        "isEnabled": false,
                        "matchDomain": "reddit.com",
                        "swapToDomain": null,
                        "keepBuiltInCleaning": true
                    }
                ],
                "userPatches": {
                    "instagram": {
                        "providerId": "instagram",
                        "isEnabled": true,
                        "addedRules": ["abcd"],
                        "removedRules": [],
                        "frontendSwaps": []
                    }
                },
                "disabledProviders": ["google"],
                "settings": { "autoSanitize": false, "hapticFeedback": true, "showToast": true, "historyLimit": -1 }
            }
        """
        val backup = (BackupCodec.decode(text) as BackupParseResult.Success).backup
        assertEquals("b5c2", backup.customRules.single().id)
        assertEquals("^https?://reddit\\.com", backup.customRules.single().urlPattern)
        assertEquals(listOf("abcd"), backup.userPatches.getValue("instagram").addedRules)
        assertEquals(setOf("google"), backup.disabledProviders)
        assertEquals(-1, backup.settings.historyLimit)
    }

    @Test
    fun `ignores unknown fields from future minor additions`() {
        val text = """{"format":"sanelink-backup","version":1,"somethingNew":true,"customRules":[]}"""
        assertTrue(BackupCodec.decode(text) is BackupParseResult.Success)
    }

    @Test
    fun `a repeated rule id gets its own id and both rules stay`() {
        val doubled = full.copy(customRules = listOf(reddit, x.copy(id = "r"), x.copy(id = "r#2"), x.copy(id = "r", name = "Third")))
        val rules = (BackupCodec.decode(BackupCodec.encode(doubled)) as BackupParseResult.Success).backup.customRules
        assertEquals(listOf("Reddit", "X", "X", "Third"), rules.map { it.name })
        // The first keeps its id, and a new one never lands on an id another rule already has
        assertEquals(listOf("r", "r#3", "r#2", "r#4"), rules.map { it.id })
    }

    @Test
    fun `distinct ids are the same on every read and leave distinct rules alone`() {
        val stored = listOf(reddit, x.copy(id = "r"), x)
        assertEquals(stored.withDistinctIds(), stored.withDistinctIds())
        assertEquals(stored.withDistinctIds(), stored.withDistinctIds().withDistinctIds())
        assertEquals(full.customRules, full.customRules.withDistinctIds())
    }

    @Test
    fun `merge adds and overwrites rules but keeps the phone's settings`() {
        val current = SaneLinkBackup(
            customRules = listOf(x.copy(name = "Old X"), CustomRule(id = "mine", name = "Mine", urlPattern = ".")),
            userPatches = mapOf("amazon" to UserPatch(providerId = "amazon")),
            disabledProviders = setOf("bing"),
            settings = BackupSettings(historyLimit = 10)
        )
        val merged = BackupCodec.combine(current, full, replace = false)
        assertEquals(listOf("r", "x", "mine"), merged.customRules.map { it.id })
        assertEquals("X", merged.customRules.first { it.id == "x" }.name)
        assertEquals(setOf("amazon", "instagram"), merged.userPatches.keys)
        assertEquals(setOf("bing", "google"), merged.disabledProviders)
        assertEquals(10, merged.settings.historyLimit)
    }

    @Test
    fun `replace makes the backup the whole setup`() {
        val current = SaneLinkBackup(customRules = listOf(CustomRule(id = "mine", name = "Mine", urlPattern = ".")))
        val replaced = BackupCodec.combine(current, full, replace = true)
        assertEquals(full.customRules, replaced.customRules)
        assertEquals(full.settings, replaced.settings)
    }

    @Test
    fun `merge adds the backup's switched-off rules to the turn all on memory`() {
        assertEquals(setOf("a", "b", "google"), BackupCodec.allOffMemoryAfterImport(setOf("a", "b"), full, replace = false))
        // No memory means not all were turned off: nothing to remember
        assertEquals(null, BackupCodec.allOffMemoryAfterImport(null, full, replace = false))
    }

    @Test
    fun `replace forgets the phone's turn all on memory`() {
        assertEquals(null, BackupCodec.allOffMemoryAfterImport(setOf("a", "b"), full, replace = true))
    }

    @Test
    fun `summary counts with plurals`() {
        assertEquals("2 custom rules, 1 patch, 1 switched-off rule", BackupCodec.summary(full))
    }
}
