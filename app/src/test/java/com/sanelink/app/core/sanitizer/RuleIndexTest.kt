package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.SaneLinkPatchesData
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RuleIndexTest {

    private lateinit var base: ClearUrlsData
    private lateinit var index: RuleIndex

    private fun rulesFile(name: String) = File("../rules/$name").let {
        if (it.exists()) it else File("rules/$name")
    }

    @Before
    fun setUp() {
        val json = Json { ignoreUnknownKeys = true }
        base = json.decodeFromString<ClearUrlsData>(rulesFile("rules.json").readText())
        val patches = json.decodeFromString<SaneLinkPatchesData>(rulesFile("patches.json").readText())
        // Bundled Instagram patch adds plain "fbclid", which the partial-token test relies on.
        val instagram = base.providers.getValue("instagram")
        val patched = instagram.copy(
            rules = (instagram.rules + patches.providers.getValue("instagram").addRules).distinct()
        )
        index = RuleIndex(ClearUrlsData(base.providers + ("instagram" to patched)))
    }

    @Test
    fun utmSourceHitsGlobalRules() {
        assertTrue("globalRules" in index.paramHits("utm_source"))
    }

    @Test
    fun fbclidHitsProviderWithExactRule() {
        val hits = index.paramHits("fbclid")
        assertTrue(hits.getValue("instagram").contains("fbclid"))
        assertTrue(hits.getValue("globalRules").contains("(?:%3F)?fbclid"))
    }

    @Test
    fun paramHitsIgnoreCase() {
        assertTrue("globalRules" in index.paramHits("UTM_SOURCE"))
    }

    @Test
    fun partialTokenHitsThroughLiteralFragment() {
        val hits = index.paramHits("fbc")
        assertEquals(listOf("fbclid"), hits["instagram"])
        // The regex rule "(?:%3F)?fbclid" neither matches "fbc" nor counts as a literal
        assertFalse("globalRules" in hits)
    }

    @Test
    fun blankTokenHitsNothing() {
        assertTrue(index.paramHits("  ").isEmpty())
    }

    @Test
    fun instagramReelAppliesToInstagram() {
        val ids = index.providersFor("https://www.instagram.com/reel/x")
        assertTrue("instagram" in ids)
        assertEquals("globalRules", ids.last())
    }

    @Test
    fun bareHostIsNormalised() {
        assertTrue("instagram" in index.providersFor("instagram.com/reel/x"))
        assertTrue(index.providersFor("not a link").isEmpty())
    }

    @Test
    fun ignoresDisabledState() {
        // RuleIndex has no notion of disabled providers; a plain index still sees them all.
        assertTrue("instagram" in RuleIndex(base).providersFor("https://instagram.com/p/1"))
    }

    @Test
    fun matchCountsSkipGlobalRules() {
        val counts = index.matchCounts(
            listOf(
                "https://www.instagram.com/reel/a",
                "instagram.com/p/b",
                "https://example.com/page"
            )
        )
        assertEquals(2, counts["instagram"])
        assertFalse("globalRules" in counts)
    }

    @Test
    fun matchCountsFindLinksInsideSharedText() {
        val counts = index.matchCounts(
            listOf(
                "Look at this https://www.instagram.com/reel/a?igsh=x!",
                // Two links to one site in one entry still count once
                "https://instagram.com/p/1 and https://instagram.com/p/2"
            )
        )
        assertEquals(2, counts["instagram"])
    }

    @Test
    fun isLinkBasics() {
        assertTrue(index.isLink("https://example.com"))
        assertTrue(index.isLink("  HTTP://example.com/a?b=c  "))
        assertTrue(index.isLink("instagram.com/reel/x"))
        assertFalse(index.isLink("utm_source"))
        assertFalse(index.isLink("https://example.com and more"))
        assertFalse(index.isLink(""))
        // No host yet (mid-typing)
        assertFalse(index.isLink("https://"))
        assertFalse(index.isLink("http://"))
    }

    @Test
    fun hostOfBasics() {
        assertEquals("instagram.com", index.hostOf("https://WWW.Instagram.com/reel/x"))
        assertEquals("instagram.com", index.hostOf("instagram.com/reel/x"))
        assertEquals("example.com", index.hostOf("https://user@example.com:8080/a"))
        assertEquals("", index.hostOf("fbclid"))
    }

    @Test
    fun customForMatchesUrlPattern() {
        val rules = listOf(
            CustomRule(id = "reddit", name = "Reddit", urlPattern = "^https?://(?:www\\.)?reddit\\.com"),
            CustomRule(id = "github", name = "GitHub", urlPattern = "github\\.com"),
            CustomRule(id = "broken", name = "Broken", urlPattern = "(")
        )
        assertEquals(setOf("reddit"), index.customFor("https://www.reddit.com/r/x?share_id=1", rules))
        assertEquals(setOf("reddit"), index.customFor("reddit.com/r/x", rules))
        assertTrue(index.customFor("https://example.com", rules).isEmpty())
    }
}
