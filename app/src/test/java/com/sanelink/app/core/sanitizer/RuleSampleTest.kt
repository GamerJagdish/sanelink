package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.ProviderRule
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RuleSampleTest {

    private lateinit var providers: Map<String, ProviderRule>

    private fun rulesFile(name: String) = File("../rules/$name").let {
        if (it.exists()) it else File("rules/$name")
    }

    @Before
    fun setUp() {
        val json = Json { ignoreUnknownKeys = true }
        providers = json.decodeFromString<ClearUrlsData>(rulesFile("rules.json").readText()).providers
    }

    private fun assertCovered(id: String, rule: ProviderRule) {
        val sample = ruleSampleUrl(id, rule)
        val matcher = ProviderMatcher.from(id, rule)
        assertTrue("$id: no matcher", matcher != null)
        assertTrue("$id: $sample isn't covered by its own rule", matcher!!.appliesTo(sample))
    }

    @Test
    fun academicSampleIsOnItsOwnSite() {
        val rule = ProviderRule(urlPattern = "^https?:\\/\\/academic\\.oup\\.com", rules = listOf("redirectedFrom"))
        val sample = ruleSampleUrl("academic.oup.com", rule)
        assertEquals("https://academic.oup.com/item?redirectedFrom=abc123&utm_source=share", sample)
        assertCovered("academic.oup.com", rule)
    }

    @Test
    fun academicSampleLosesItsTracker() {
        val rule = providers.getValue("academic.oup.com")
        val sample = ruleSampleUrl("academic.oup.com", rule)
        val result = UrlSanitizer(ClearUrlsData(mapOf("academic.oup.com" to rule))).sanitizeSingleUrl(sample)
        assertTrue(result.removedParameters.contains("redirectedFrom"))
    }

    @Test
    fun instagramAndAmazonSamplesAreCovered() {
        assertCovered("instagram", providers.getValue("instagram"))
        assertCovered("amazon", providers.getValue("amazon"))
    }

    @Test
    fun regexParamsAreLeftOut() {
        val rule = ProviderRule(
            urlPattern = "^https?:\\/\\/(?:[a-z0-9-]+\\.)*?example\\.org",
            rules = listOf("utm_[a-z]+", "ref_?id", "(?:%3F)?trk")
        )
        val sample = ruleSampleUrl("example.org", rule)
        assertEquals("https://example.org/item?utm_source=share", sample)
        assertCovered("example.org", rule)
    }

    @Test
    fun pathBoundRuleFallsBackToRoot() {
        val rule = ProviderRule(urlPattern = "^https?:\\/\\/shop\\.example\\.net\\/(?:\\?|$)", rules = listOf("cid"))
        val sample = ruleSampleUrl("shop", rule)
        assertEquals("https://shop.example.net/?cid=abc123&utm_source=share", sample)
        assertCovered("shop", rule)
    }

    @Test
    fun patternsAreWrittenOut() {
        assertEquals("https://net-parade.it", writtenOut("^https?:\\/\\/(?:[a-z0-9-]+\\.)*?net\\-parade\\.it"))
        assertEquals("https://www.shutterstock.com", writtenOut("https?:\\/\\/([a-z0-9-.]*\\.)shutterstock\\.com"))
        assertEquals("https://nikkei.com", writtenOut("^https?://(?:[a-z0-9-]+\\.)*?nikkei\\.co(?:m|\\.jp)"))
        assertEquals("https://mercadolibre.com", writtenOut("^https?:\\/\\/(?:[a-z0-9-]+\\.)*?mercadoli[bv]re\\.com"))
        assertEquals("https://marketscreener.com/search/?", writtenOut("^https?:\\/\\/(?:[a-z0-9-]+\\.)*?marketscreener\\.com\\/search\\/\\?"))
        assertEquals(null, writtenOut(".*"))
    }

    @Test
    fun genericSamplesFallUnderTheirRules() {
        val skipped = setOf(UrlSanitizer.GLOBAL_RULES)
        val misses = providers
            .filterKeys { it !in skipped }
            .filter { (_, rule) -> rule.redirections.isEmpty() && rule.exceptions.isEmpty() }
            .filter { (id, rule) -> ProviderMatcher.from(id, rule)?.appliesTo(ruleSampleUrl(id, rule)) == false }
            .keys
        assertTrue("Samples not covered: $misses", misses.isEmpty())
    }

    @Test
    fun handWrittenSamplesFallUnderTheirRules() {
        for (id in listOf("amazon", "twitter", "x", "youtube", "reddit", "tiktok.com", "instagram", "spotify.com", "aliexpress", "ebay", "google")) {
            assertCovered(id, providers.getValue(id))
        }
    }

    @Test
    fun youtubeSampleStaysOnYoutube() {
        val sample = ruleSampleUrl("youtube", providers.getValue("youtube"))
        assertTrue(sample, sample.startsWith("https://www.youtube.com/watch?"))
    }

    @Test
    fun twitterSampleIsOnTwitter() {
        assertTrue(ruleSampleUrl("twitter", providers.getValue("twitter")).startsWith("https://twitter.com/"))
        assertTrue(ruleSampleUrl("x", providers.getValue("x")).startsWith("https://x.com/"))
    }
}
