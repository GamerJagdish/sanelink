package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.SaneLinkPatchesData
import com.sanelink.app.core.model.UserPatch
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

/** "Keep" on a built-in tracker keeps it, even where globalRules or a pattern rule also match it. */
class KeptParamsTest {

    private lateinit var data: ClearUrlsData

    private fun rulesFile(name: String) = File("../rules/$name").let {
        if (it.exists()) it else File("rules/$name")
    }

    @Before
    fun setUp() {
        val json = Json { ignoreUnknownKeys = true }
        val base = json.decodeFromString<ClearUrlsData>(rulesFile("rules.json").readText())
        val patches = json.decodeFromString<SaneLinkPatchesData>(rulesFile("patches.json").readText())
        val instagram = base.providers.getValue("instagram")
        val patch = patches.providers.getValue("instagram")
        val patched = instagram.copy(rules = (instagram.rules + patch.addRules).filterNot { it in patch.removeRules }.distinct())
        data = ClearUrlsData(base.providers + ("instagram" to patched))
    }

    private fun sanitizerWith(patch: UserPatch): UrlSanitizer {
        val rule = data.providers.getValue(patch.providerId)
        return UrlSanitizer(ClearUrlsData(data.providers + (patch.providerId to patch.applyTo(rule))))
    }

    @Test
    fun keptUtmSourceStaysOnInstagram() {
        val sanitizer = sanitizerWith(UserPatch("instagram", removedRules = listOf("utm_source")))
        val result = sanitizer.sanitizeSingleUrl("https://www.instagram.com/p/X/?utm_source=ig_web_copy_link&igsh=abc")
        assertEquals("https://www.instagram.com/p/X/?utm_source=ig_web_copy_link", result.cleanText)
        assertEquals(listOf("igsh"), result.removedParameters)
    }

    @Test
    fun keptNameBeatsTheFourLetterRule() {
        val sanitizer = sanitizerWith(UserPatch("instagram", removedRules = listOf("igsh")))
        val result = sanitizer.sanitizeSingleUrl("https://www.instagram.com/reel/A/?IGSH=abc&lqvp=def")
        assertEquals("https://www.instagram.com/reel/A/?IGSH=abc", result.cleanText)
    }

    @Test
    fun keptOnlyOnThatProvidersLinks() {
        val sanitizer = sanitizerWith(UserPatch("instagram", removedRules = listOf("utm_source")))
        val result = sanitizer.sanitizeSingleUrl("https://example.com/a?utm_source=x")
        assertEquals("https://example.com/a", result.cleanText)
    }

    @Test
    fun keptGlobalTrackerStaysOnYoutube() {
        val sanitizer = sanitizerWith(UserPatch("youtube", removedRules = listOf("gclid")))
        val result = sanitizer.sanitizeSingleUrl("https://www.youtube.com/watch?v=1&gclid=abc&si=def")
        assertEquals("https://www.youtube.com/watch?v=1&gclid=abc", result.cleanText)
    }

    @Test
    fun instagramFourLetterRuleStillWorksWithoutKeeps() {
        val sanitizer = sanitizerWith(UserPatch("instagram"))
        val result = sanitizer.sanitizeSingleUrl("https://www.instagram.com/reel/A/?lqvp=abc&utm_source=x&next=%2F")
        assertEquals("https://www.instagram.com/reel/A/?next=%2F", result.cleanText)
    }
}
