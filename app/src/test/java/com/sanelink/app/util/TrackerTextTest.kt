package com.sanelink.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackerTextTest {

    @Test
    fun `a cleaned link says how many trackers went`() {
        assertEquals(" (Removed 1 tracker)", removedNote(1))
        assertEquals(" (Removed 3 trackers)", removedNote(3))
        assertEquals("SaneLink: removed 1 tracker", autoCleanedMessage(1))
        assertEquals("SaneLink: removed 3 trackers", autoCleanedMessage(3))
    }

    @Test
    fun `a link cleaned without removing a tracker names no number`() {
        assertEquals("", removedNote(0))
        assertEquals("SaneLink: clean link copied", autoCleanedMessage(0))
    }
}
