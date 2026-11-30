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
}
