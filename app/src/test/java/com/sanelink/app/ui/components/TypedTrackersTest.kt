package com.sanelink.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TypedTrackersTest {

    @Test
    fun namesComeOutOfPastedQueries() {
        assertEquals(listOf("a", "b", "c"), trackerNames("a=1, ?b&c"))
        assertEquals(emptyList<String>(), trackerNames("  "))
    }

    @Test
    fun trackerLeftInTheFieldIsSaved() {
        // Typed but not added with +: Save still keeps it
        assertEquals(listOf("utm_source", "share_id"), withTypedTrackers(listOf("utm_source"), "share_id"))
    }

    @Test
    fun typedTrackerAlreadyListedIsNotDoubled() {
        assertEquals(listOf("share_id"), withTypedTrackers(listOf("share_id"), "SHARE_ID"))
        assertEquals(listOf("share_id"), withTypedTrackers(emptyList(), "share_id share_id"))
    }

    @Test
    fun emptyFieldChangesNothing() {
        assertEquals(listOf("si"), withTypedTrackers(listOf("si"), ""))
    }
}
