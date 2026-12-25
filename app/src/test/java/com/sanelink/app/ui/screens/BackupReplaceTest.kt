package com.sanelink.app.ui.screens

import com.sanelink.app.core.history.CleanSource
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.history.RecentLinks
import org.junit.Assert.assertEquals
import org.junit.Test

/** What "Replace all" says about the recent links a backup's lower "Keep" setting deletes. */
class BackupReplaceTest {

    private val setup = "The backup becomes your whole setup, settings included"

    @Test
    fun `links lost is what the import really trims`() {
        // -5: a hand-edited backup, which trims like Off
        for (limit in RecentLinks.LIMIT_CHOICES + listOf(1, -5)) for (saved in listOf(0, 1, 10, 11, 60)) {
            val links = List(saved) { RecentLink(original = "o$it", clean = "c$it", source = CleanSource.AUTO) }
            assertEquals("limit $limit, $saved saved", saved - RecentLinks.trim(links, limit).size, linksLost(limit, saved))
        }
    }

    @Test
    fun `says how many links go`() {
        assertEquals(setup, replaceLine(lost = 0, saved = 20))
        assertEquals(setup, replaceLine(lost = 0, saved = 0))
        assertEquals("$setup. 1 older recent link will be deleted.", replaceLine(lost = 1, saved = 11))
        assertEquals("$setup. 40 older recent links will be deleted.", replaceLine(lost = 40, saved = 60))
        assertEquals("$setup. All 20 recent links will be deleted.", replaceLine(lost = 20, saved = 20))
        assertEquals("$setup. 1 recent link will be deleted.", replaceLine(lost = 1, saved = 1))
    }
}
