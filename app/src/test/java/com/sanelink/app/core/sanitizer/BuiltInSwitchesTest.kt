package com.sanelink.app.core.sanitizer

import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltInSwitchesTest {

    private val all = setOf("amazon", "google", "reddit", "youtube")

    /** Only YouTube was switched off by hand. */
    private val start = BuiltInSwitches(setOf("youtube"))

    @Test
    fun `off then on restores the rules that were off`() {
        val off = start.allOff(all)
        assertEquals(BuiltInSwitches(all, setOf("youtube")), off)
        assertEquals(start, off.allOn(all))
    }

    @Test
    fun `a set picked by hand after all off is what the next pause comes back to`() {
        val picked = start.allOff(all).withRule("google", enabled = true).withRule("reddit", enabled = true)
        assertEquals(setOf("amazon", "youtube"), picked.disabled)
        val back = picked.allOff(all).allOn(all)
        assertEquals(BuiltInSwitches(picked.disabled), back)
        // However often it's paused
        assertEquals(back, back.allOff(all).allOn(all))
    }

    @Test
    fun `a rule flipped on and off again still leaves the memory`() {
        val flipped = start.allOff(all).withRule("google", enabled = true).withRule("google", enabled = false)
        assertEquals(start, flipped.allOn(all))
    }

    @Test
    fun `a second tap before the first one shows changes nothing`() {
        val off = start.allOff(all)
        assertEquals(off, off.allOff(all))
        assertEquals(start, off.allOn(all).allOn(all))
    }

    @Test
    fun `rules all switched off by hand leave no memory, so the master turns everything on`() {
        val byHand = all.fold(BuiltInSwitches(emptySet())) { s, id -> s.withRule(id, enabled = false) }
        assertEquals(BuiltInSwitches(all), byHand)
        assertEquals(byHand, byHand.allOff(all))
        assertEquals(BuiltInSwitches(emptySet()), byHand.allOn(all))
    }

    @Test
    fun `the memory ends once the rules it would bring back are on`() {
        val back = (all - "youtube").fold(start.allOff(all)) { s, id -> s.withRule(id, enabled = true) }
        assertEquals(start, back)
        // What's switched off from here on is the new setup to come back to
        val changed = back.withRule("youtube", enabled = true).withRule("amazon", enabled = false)
        assertEquals(changed, changed.allOff(all).allOn(all))
    }

    @Test
    fun `rules that no longer exist are not brought back as off`() {
        val old = BuiltInSwitches(setOf("youtube", "gone")).allOff(all)
        assertEquals(start, old.allOn(all))
    }

    @Test
    fun `nothing changes while the rules are still loading`() {
        assertEquals(start, start.allOff(emptySet()))
        assertEquals(start, start.allOn(emptySet()))
    }
}
