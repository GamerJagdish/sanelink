package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.SaneLinkPatchesData
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** Guards rules/patches.json: a typo there silently disables a rule at runtime. */
class BundledPatchesTest {

    private val patches: SaneLinkPatchesData by lazy {
        val f = File("../rules/patches.json").let { if (it.exists()) it else File("rules/patches.json") }
        Json { ignoreUnknownKeys = true }.decodeFromString<SaneLinkPatchesData>(f.readText())
    }

    @Test
    fun `every regex in patches json compiles`() {
        val broken = mutableListOf<String>()
        fun check(provider: String, kind: String, pattern: String) {
            try {
                Regex(pattern)
            } catch (e: Exception) {
                broken.add("$provider.$kind: $pattern (${e.message})")
            }
        }
        for ((id, patch) in patches.providers) {
            patch.urlPattern?.let { check(id, "urlPattern", it) }
            (patch.addRules + patch.addReferralMarketing).forEach { check(id, "rule", "^(?:$it)$") }
            patch.addRawRules.forEach { check(id, "rawRule", it) }
            patch.addExceptions.forEach { check(id, "exception", it) }
            patch.addRedirections.forEach { check(id, "redirection", it) }
        }
        if (broken.isNotEmpty()) fail("Invalid patterns:\n" + broken.joinToString("\n"))
    }

    @Test
    fun `every patched provider exists upstream or brings its own pattern`() {
        // A patch for an id rules.json doesn't have, and without a urlPattern, is dropped silently
        val f = File("../rules/rules.json").let { if (it.exists()) it else File("rules/rules.json") }
        val upstream = Json { ignoreUnknownKeys = true }.decodeFromString<ClearUrlsData>(f.readText()).providers.keys
        val orphans = patches.providers
            .filter { (id, patch) -> id !in upstream && patch.urlPattern.isNullOrBlank() && !patch.removeProvider }
            .keys
        assertTrue("Patches for unknown providers: $orphans", orphans.isEmpty())
    }

    @Test
    fun `tiktok patch strips its trackers`() {
        val f = File("../rules/rules.json").let { if (it.exists()) it else File("rules/rules.json") }
        val base = Json { ignoreUnknownKeys = true }.decodeFromString<ClearUrlsData>(f.readText())
        val patch = patches.providers.getValue("tiktok.com")
        val tiktok = base.providers.getValue("tiktok.com")
        val patched = tiktok.copy(rules = (tiktok.rules + patch.addRules).distinct())
        val result = UrlSanitizer(ClearUrlsData(base.providers + ("tiktok.com" to patched)))
            .sanitizeSingleUrl("https://www.tiktok.com/@u/video/123?checksum=abc&sec_user_id=MS4w&lang=en")
        assertEquals("https://www.tiktok.com/@u/video/123?lang=en", result.cleanText)
    }

    @Test
    fun `threads patch covers both domains`() {
        val pattern = Regex(patches.providers.getValue("threads").urlPattern!!, RegexOption.IGNORE_CASE)
        assertTrue(pattern.containsMatchIn("https://www.threads.com/@user/post/abc"))
        assertTrue(pattern.containsMatchIn("https://threads.net/@user/post/abc"))
    }
}
