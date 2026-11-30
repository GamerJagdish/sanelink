package com.sanelink.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddTrackerDecisionTest {

    private val base = listOf("igshid", "utm_[a-z]+")

    @Test
    fun blankIsIgnored() {
        assertEquals(AddDecision.Ignore, decideAdd("   ", base, emptyList(), emptyList()))
        assertEquals(AddDecision.Ignore, decideAdd("=abc", base, emptyList(), emptyList()))
    }

    @Test
    fun queryPieceIsTrimmedToItsName() {
        assertEquals(AddDecision.Add("ref_id"), decideAdd(" ?ref_id=abc123 ", base, emptyList(), emptyList()))
        assertEquals(AddDecision.Add("ref_id"), decideAdd("&ref_id", base, emptyList(), emptyList()))
        assertEquals(AddDecision.Add("ref_id"), decideAdd("#ref_id", base, emptyList(), emptyList()))
    }

    @Test
    fun brokenPatternOrSpacesAreInvalid() {
        assertEquals(AddDecision.Invalid, decideAdd("utm_(", base, emptyList(), emptyList()))
        assertEquals(AddDecision.Invalid, decideAdd("ref id", base, emptyList(), emptyList()))
    }

    @Test
    fun keptBuiltInIsStrippedAgain() {
        assertEquals(AddDecision.Unkeep("igshid"), decideAdd("IGSHID", base, listOf("igshid"), emptyList()))
    }

    @Test
    fun activeOrAddedIsAlreadyStripped() {
        assertEquals(AddDecision.AlreadyStripped("igshid"), decideAdd("igshid", base, emptyList(), emptyList()))
        assertEquals(AddDecision.AlreadyStripped("ref_id"), decideAdd("Ref_Id", base, emptyList(), listOf("ref_id")))
    }

    @Test
    fun shortPathKeepsWhatFits() {
        assertEquals("/p/Cxyz123", shortPath("https://www.instagram.com/p/Cxyz123/?igshid=abc"))
        assertEquals("/r/technology/…", shortPath("https://www.reddit.com/r/technology/comments/xyz/"))
        assertEquals("/watch", shortPath("https://www.youtube.com/watch?v=abc"))
        assertEquals("/averyveryverylon…", shortPath("https://example.com/averyveryverylongsegment"))
        assertNull(shortPath("https://example.com/"))
        assertNull(shortPath("https://example.com?utm_source=x"))
    }
}
