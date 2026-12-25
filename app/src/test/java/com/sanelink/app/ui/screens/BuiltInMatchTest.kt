package com.sanelink.app.ui.screens

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.sanitizer.DomainSwapper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** Which built-in rule the custom rule editor says is "already built in" for a link pattern. */
class BuiltInMatchTest {

    private val providers by lazy {
        val rulesFile = File("../rules/rules.json").let { if (it.exists()) it else File("rules/rules.json") }
        compileProviderPatterns(Json { ignoreUnknownKeys = true }.decodeFromString<ClearUrlsData>(rulesFile.readText()))
    }

    private fun match(pattern: String, name: String = "") =
        findMatchingProvider(providers, name = name, sites = sitesInPattern(pattern), regexText = pattern)

    @Test
    fun aPatternWithAnXIsNotTheXRule() {
        assertNull(match("^https?://(?:www\\.)?example\\.org/"))
        assertNull(match("^https?://(?:www\\.)?mysite\\.dev/(.*)\\.xhtml"))
        assertNull(match("x"))
        assertNull(match(DomainSwapper.urlPatternFor("example.org")))
    }

    @Test
    fun theXSiteIsStillTheXRule() {
        assertEquals("x", match("^https?://(?:www\\.)?x\\.com"))
        assertEquals("x", match("^https?://([a-z0-9-]+\\.)*x\\.com/"))
        assertEquals("x", match(DomainSwapper.urlPatternFor("x.com")))
        assertEquals("x", match("https://x.com/jack"))
    }

    @Test
    fun aRuleIsMatchedByItsSiteOrItsWholeName() {
        assertEquals("reddit", match("^https?://(?:www\\.)?reddit\\.com"))
        assertEquals("google", match("^https?://(?:www\\.)?google\\.[a-z.]+/"))
        assertEquals("youtube", match("youtu\\.be"))
        // Part of a longer name is another site
        assertNull(match("^https?://climbing\\.org"))
    }

    @Test
    fun sitesComeOutOfAPattern() {
        assertEquals(listOf("twitter.com", "x.com"), sitesInPattern("^https?://(?:www\\.)?(?:twitter|x)\\.com"))
        assertEquals(listOf("reddit.com"), sitesInPattern(DomainSwapper.urlPatternFor("reddit.com")))
        assertEquals(emptyList<String>(), sitesInPattern(".*"))
    }
}
