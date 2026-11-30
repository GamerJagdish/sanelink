package com.sanelink.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class FeelTitleLinesTest {

    @Test
    fun `each word gets its own line`() {
        assertEquals("Haptic\nfeedback", feelTitleLines("Haptic feedback"))
        assertEquals("Toast\nnotification", feelTitleLines("Toast notification"))
    }

    @Test
    fun `extra spaces never make empty lines`() {
        assertEquals("Toast\nnotification", feelTitleLines("  Toast   notification "))
    }

    @Test
    fun `one word stays one line`() {
        assertEquals("Haptics", feelTitleLines("Haptics"))
    }
}
