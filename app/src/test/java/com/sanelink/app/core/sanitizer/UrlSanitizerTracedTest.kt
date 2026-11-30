package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.ProviderRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** [UrlSanitizer.sanitizeSingleUrlTraced]: what the rule editor's live test learns from the engine. */
class UrlSanitizerTracedTest {

    private val google = ClearUrlsData(
        providers = mapOf(
            "google" to ProviderRule(
                urlPattern = "^https?://(?:www\\.)?google\\.com",
                redirections = listOf("^https?://(?:www\\.)?google\\.com/url\\?.*?q=([^&]+)")
            )
        )
    )

    private val redditRule = CustomRule(
        id = "reddit",
        name = "Reddit",
        urlPattern = DomainSwapper.urlPatternFor("reddit.com"),
        stripParameters = listOf("share_id"),
        matchDomain = "reddit.com",
        swapToDomain = "redlib.catsarch.com"
    )

    @Test
    fun `a rule that cleans a redirect target counts as matching it`() {
        val sanitizer = UrlSanitizer(google, listOf(redditRule))
        val (result, trace) = sanitizer.sanitizeSingleUrlTraced(
            "https://www.google.com/url?q=https://www.reddit.com/r/x?share_id=1"
        )
        assertEquals("https://redlib.catsarch.com/r/x", result.cleanText)
        assertTrue("reddit" in trace.matched)
        assertEquals(listOf("share_id"), trace.removedBy("reddit"))
    }

    @Test
    fun `a rule that doesn't match is not traced`() {
        val other = CustomRule(id = "x", name = "X", urlPattern = DomainSwapper.urlPatternFor("x.com"), stripParameters = listOf("s"))
        val (_, trace) = UrlSanitizer(google, listOf(other, redditRule))
            .sanitizeSingleUrlTraced("https://www.reddit.com/r/x?share_id=1&s=2")
        assertEquals(setOf("reddit"), trace.matched)
        assertTrue(trace.removedBy("x").isEmpty())
    }

    @Test
    fun `each rule is credited with only what it removed`() {
        val first = CustomRule(
            id = "first",
            name = "First",
            urlPattern = DomainSwapper.urlPatternFor("reddit.com"),
            stripParameters = listOf("share_id"),
            keepBuiltInCleaning = true
        )
        val second = redditRule.copy(id = "second", stripParameters = listOf("share_id", "rdt"))
        val (result, trace) = UrlSanitizer(google, listOf(first, second))
            .sanitizeSingleUrlTraced("https://reddit.com/r/x?share_id=1&rdt=2")
        assertEquals(listOf("share_id", "rdt"), result.removedParameters)
        assertEquals(listOf("share_id"), trace.removedBy("first"))
        assertEquals(listOf("rdt"), trace.removedBy("second"))
    }

    @Test
    fun `traced cleaning matches plain cleaning, budget or not`() {
        val rewrite = CustomRule(
            id = "rw",
            name = "Rewrite",
            urlPattern = "^https?://(?:www\\.)?reddit\\.com",
            rewritePattern = "^https?://(?:www\\.)?reddit\\.com/(.*)",
            rewriteReplacement = "https://redlib.catsarch.com/$1"
        )
        val sanitizer = UrlSanitizer(google, listOf(rewrite))
        val url = "https://www.google.com/url?q=https%3A%2F%2Fwww.reddit.com%2Fr%2Fx%3Futm_source%3Dshare&sa=D"
        val plain = sanitizer.sanitizeSingleUrl(url)
        assertEquals(plain, sanitizer.sanitizeSingleUrlTraced(url).first)
        assertEquals(plain, sanitizer.sanitizeSingleUrlTraced(url, RegexBudget(10_000)).first)
    }

    @Test
    fun `a runaway pattern stops when its budget runs out`() {
        val runaway = CustomRule(id = "slow", name = "Slow", urlPattern = RUNAWAY)
        val sanitizer = UrlSanitizer(customRules = listOf(runaway))
        val started = System.nanoTime()
        try {
            sanitizer.sanitizeSingleUrlTraced("https://example.com/" + "a".repeat(40) + "c", RegexBudget(50))
            fail("expected the budget to stop the match")
        } catch (e: RegexStoppedException) {
            assertTrue(e.timedOut)
        }
        assertTrue("stopped promptly", System.nanoTime() - started < 5_000_000_000L)
    }

    @Test
    fun `a called off run stops without timing out`() {
        val runaway = CustomRule(id = "slow", name = "Slow", urlPattern = RUNAWAY)
        val sanitizer = UrlSanitizer(customRules = listOf(runaway))
        try {
            sanitizer.sanitizeSingleUrlTraced(
                "https://example.com/" + "a".repeat(40) + "c",
                RegexBudget(60_000, isActive = { false })
            )
            fail("expected the run to be called off")
        } catch (e: RegexStoppedException) {
            assertFalse(e.timedOut)
        }
    }

    @Test
    fun `a runaway rewrite stops too instead of being swallowed`() {
        val rewrite = CustomRule(
            id = "rw",
            name = "Rewrite",
            urlPattern = "example",
            rewritePattern = RUNAWAY,
            rewriteReplacement = "x"
        )
        try {
            UrlSanitizer(customRules = listOf(rewrite))
                .sanitizeSingleUrlTraced("https://example.com/" + "a".repeat(40) + "c", RegexBudget(50))
            fail("expected the budget to stop the rewrite")
        } catch (e: RegexStoppedException) {
            assertTrue(e.timedOut)
        }
    }

    private companion object {
        /** Polynomial backtracking of a high degree: runs for ages on a long run of a's with no x. */
        const val RUNAWAY = "(.*a){20}x"
    }
}
