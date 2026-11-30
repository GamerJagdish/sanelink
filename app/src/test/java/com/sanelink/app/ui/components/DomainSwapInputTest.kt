package com.sanelink.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainSwapInputTest {

    @Test
    fun blankTargetIsNoSwap() {
        val input = parseDomainSwapInput("reddit.com", "  ")
        assertTrue(input.isEmpty)
        assertFalse(input.isValid)
    }

    @Test
    fun validTargetIsASwap() {
        val input = parseDomainSwapInput("reddit.com", "redlib.catsarch.com")
        assertFalse(input.isEmpty)
        assertTrue(input.isValid)
        assertEquals("redlib.catsarch.com", input.to)
    }

    @Test
    fun typedTargetThatIsNotASiteIsNeitherEmptyNorValid() {
        // Saving must wait for a real site instead of dropping what was typed
        val input = parseDomainSwapInput("x.com", "fixupx")
        assertNull(input.to)
        assertFalse(input.isEmpty)
        assertFalse(input.isValid)
    }

    @Test
    fun sameSiteTargetIsNotValid() {
        val input = parseDomainSwapInput("x.com", "x.com")
        assertFalse(input.isEmpty)
        assertFalse(input.isValid)
    }

    @Test
    fun missingSourceSiteSaysWhySaveIsOff() {
        // Only "Open on" filled: Save is off, so "Links on" must show why
        val input = parseDomainSwapInput("", "example.org")
        assertFalse(input.isEmpty)
        assertFalse(input.isValid)
        assertEquals("Enter the website these links are on", swapFromError("", input))
    }

    @Test
    fun sourceSiteErrors() {
        assertNull(swapFromError("", parseDomainSwapInput("", "")))
        assertNull(swapFromError("reddit.com", parseDomainSwapInput("reddit.com", "rxddit.com")))
        assertEquals(
            "Enter a website like instagram.com",
            swapFromError("reddit", parseDomainSwapInput("reddit", "rxddit.com"))
        )
    }
}
