package com.sanelink.app.core.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentLinksTest {

    private fun link(n: Int) = RecentLink(
        id = "id$n",
        original = "https://example.com/$n?utm_source=x",
        clean = "https://example.com/$n",
        source = CleanSource.AUTO,
        timestamp = n.toLong()
    )

    @Test
    fun `newest entry goes first`() {
        val list = RecentLinks.add(listOf(link(1)), link(2), limit = 20)
        assertEquals(listOf("id2", "id1"), list.map { it.id })
    }

    @Test
    fun `limit keeps only the newest entries`() {
        var list = emptyList<RecentLink>()
        for (n in 1..12) list = RecentLinks.add(list, link(n), limit = 10)
        assertEquals(10, list.size)
        assertEquals("id12", list.first().id)
        assertEquals("id3", list.last().id)
    }

    @Test
    fun `unlimited keeps everything and off keeps nothing`() {
        var list = emptyList<RecentLink>()
        for (n in 1..60) list = RecentLinks.add(list, link(n), limit = RecentLinks.UNLIMITED)
        assertEquals(60, list.size)
        assertTrue(RecentLinks.add(list, link(61), limit = RecentLinks.OFF).isEmpty())
    }

    @Test
    fun `cleaning the same link again moves it to the top without duplicating`() {
        val again = link(1).copy(id = "again", timestamp = 99)
        val list = RecentLinks.add(listOf(link(2), link(1)), again, limit = 20)
        assertEquals(listOf("again", "id2"), list.map { it.id })
    }

    @Test
    fun `a link cleaned earlier and logged later goes in at its own time`() {
        val list = RecentLinks.add(listOf(link(9), link(5), link(1)), link(3), limit = 20)
        assertEquals(listOf("id9", "id5", "id3", "id1"), list.map { it.id })
        val oldest = RecentLinks.add(listOf(link(9), link(5)), link(2), limit = 20)
        assertEquals(listOf("id9", "id5", "id2"), oldest.map { it.id })
    }

    @Test
    fun `a late older clean of a link never replaces its newer entry`() {
        val newer = link(1).copy(id = "newer", timestamp = 50)
        val list = RecentLinks.add(listOf(link(60), newer), link(1), limit = 20)
        assertEquals(listOf("id60", "newer"), list.map { it.id })
    }

    @Test
    fun `restore puts the entry back by timestamp`() {
        val list = RecentLinks.restore(listOf(link(5), link(3), link(1)), link(2), limit = 20)
        assertEquals(listOf("id5", "id3", "id2", "id1"), list.map { it.id })
        val top = RecentLinks.restore(listOf(link(3), link(1)), link(9), limit = 20)
        assertEquals(listOf("id9", "id3", "id1"), top.map { it.id })
    }

    @Test
    fun `restore applies the limit`() {
        val list = RecentLinks.restore(listOf(link(5), link(4), link(3)), link(1), limit = 3)
        assertEquals(listOf("id5", "id4", "id3"), list.map { it.id })
        val kept = RecentLinks.restore(listOf(link(5), link(4), link(3)), link(6), limit = 3)
        assertEquals(listOf("id6", "id5", "id4"), kept.map { it.id })
    }

    @Test
    fun `restore does not duplicate an id`() {
        val list = RecentLinks.restore(listOf(link(3), link(2), link(1)), link(2), limit = 20)
        assertEquals(listOf("id3", "id2", "id1"), list.map { it.id })
    }

    @Test
    fun `newer clean of the same link wins over restore`() {
        val newer = link(1).copy(id = "newer", timestamp = 10)
        val current = listOf(newer, link(2))
        assertEquals(current, RecentLinks.restore(current, link(1), limit = 20))

        val older = link(1).copy(id = "older", timestamp = 0)
        val replaced = RecentLinks.restore(listOf(link(2), older), link(1), limit = 20)
        assertEquals(listOf("id2", "id1"), replaced.map { it.id })
    }

    @Test
    fun `restore with history off keeps nothing`() {
        assertTrue(RecentLinks.restore(listOf(link(2)), link(1), limit = RecentLinks.OFF).isEmpty())
    }

    @Test
    fun `lowering the limit trims existing entries`() {
        val list = (1..30).map { link(it) }
        assertEquals(10, RecentLinks.trim(list, 10).size)
        assertEquals(30, RecentLinks.trim(list, RecentLinks.UNLIMITED).size)
        assertTrue(RecentLinks.trim(list, RecentLinks.OFF).isEmpty())
    }
}
