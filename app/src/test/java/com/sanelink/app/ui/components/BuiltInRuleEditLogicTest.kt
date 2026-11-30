package com.sanelink.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInRuleEditLogicTest {

    private val instagram: (String) -> Boolean = { it.contains("instagram.com") }

    @Test
    fun pasteTakesTheLinkOutOfShareText() {
        val text = "Look at this https://www.instagram.com/p/Cxyz123/?igsh=abc&utm_source=ig!"
        assertEquals("https://www.instagram.com/p/Cxyz123/?igsh=abc&utm_source=ig", pastedSample(text, instagram))
    }

    @Test
    fun pastePrefersALinkTheRuleCovers() {
        val text = "via https://example.com/a and https://instagram.com/reel/1?igsh=x"
        assertEquals("https://instagram.com/reel/1?igsh=x", pastedSample(text, instagram))
    }

    @Test
    fun pasteFallsBackToTheFirstLinkThenTheText() {
        assertEquals("https://example.com/a?b=1", pastedSample("see https://example.com/a?b=1", instagram))
        assertEquals("not a link", pastedSample("  not a link \n", instagram))
    }

    @Test
    fun leavingChipsKeepTheirPlaceUntilGone() {
        assertEquals(listOf("a", "b", "c"), chipsWithLeaving(listOf("a", "c"), mapOf("b" to 1)))
        assertEquals(listOf("b", "a"), chipsWithLeaving(listOf("a"), mapOf("b" to 0)))
        // An index past the end lands last
        assertEquals(listOf("a", "z"), chipsWithLeaving(listOf("a"), mapOf("z" to 5)))
    }

    @Test
    fun aChipBackInTheRuleIsShownOnce() {
        assertEquals(listOf("a", "b"), chipsWithLeaving(listOf("a", "b"), mapOf("b" to 0)))
    }

    @Test
    fun invalidTargetIsNotAnEmptySwap() {
        val typo = parseDomainSwapInput("instagram.com", "ddinstagram")
        assertFalse(typo.isEmpty)
        assertFalse(typo.isValid)
        val spaced = parseDomainSwapInput("instagram.com", "dd instagram.com")
        assertFalse(spaced.isEmpty || spaced.isValid)
    }

    @Test
    fun blankTargetIsEmptyAndAWebsiteIsValid() {
        assertTrue(parseDomainSwapInput("instagram.com", "  ").isEmpty)
        val ok = parseDomainSwapInput("instagram.com", "ddinstagram.com")
        assertFalse(ok.isEmpty)
        assertTrue(ok.isValid)
    }
}
