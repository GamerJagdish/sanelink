package com.sanelink.app.core.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentLinkTextTest {

    private fun marked(original: String, removed: List<String>): List<String> =
        trackerRanges(original, removed).map { original.substring(it) }

    @Test
    fun `utm pairs are found mid query and at the end`() {
        val url = "https://example.com/a?id=1&utm_source=x&page=2&utm_medium=y"
        assertEquals(listOf("utm_source=x", "utm_medium=y"), marked(url, listOf("utm_medium", "utm_source")))
    }

    @Test
    fun `range excludes the separator`() {
        val url = "https://example.com/?a=1&utm_source=x"
        val range = trackerRanges(url, listOf("utm_source")).single()
        assertEquals(url.indexOf("utm_source"), range.first)
        assertEquals(url.length - 1, range.last)
    }

    @Test
    fun `only parameter is found`() {
        assertEquals(listOf("si=x"), marked("https://youtu.be/abc?si=x", listOf("si")))
    }

    @Test
    fun `every occurrence of a repeated key is found`() {
        val url = "https://example.com/?fbclid=a&q=1&fbclid=b"
        assertEquals(listOf("fbclid=a", "fbclid=b"), marked(url, listOf("fbclid")))
    }

    @Test
    fun `fragment is never searched`() {
        val url = "https://example.com/?utm_source=x#utm_source=y&utm_medium=z"
        assertEquals(listOf("utm_source=x"), marked(url, listOf("utm_source", "utm_medium")))
        assertEquals(listOf("utm_medium"), unplacedTrackers(listOf("utm_source", "utm_medium"), trackerRanges(url, listOf("utm_source", "utm_medium")), url))
    }

    @Test
    fun `path is never searched and no query means no ranges`() {
        assertTrue(trackerRanges("https://example.com/utm_source=x", listOf("utm_source")).isEmpty())
        assertTrue(trackerRanges("https://example.com/#a?utm_source=x", listOf("utm_source")).isEmpty())
    }

    @Test
    fun `key without a value is found`() {
        val url = "https://example.com/?ref&q=1"
        assertEquals(listOf("ref"), marked(url, listOf("ref")))
    }

    @Test
    fun `name missing from the query is unplaced`() {
        val url = "https://example.com/?utm_source=x"
        val removed = listOf("gclid", "utm_source", "fbclid")
        val ranges = trackerRanges(url, removed)
        assertEquals(listOf("utm_source=x"), ranges.map { url.substring(it) })
        assertEquals(listOf("gclid", "fbclid"), unplacedTrackers(removed, ranges, url))
    }

    @Test
    fun `redirect entries are labelled and always unplaced`() {
        val url = "https://www.google.com/url?q=https%3A%2F%2Fexample.com&sa=D"
        val removed = listOf("redirect:google", "utm_source")
        val ranges = trackerRanges(url, removed)
        assertTrue(ranges.isEmpty())
        assertEquals(listOf("utm_source", "redirect:google"), unplacedTrackers(removed, ranges, url))
        assertEquals("Unwrapped from Google", redirectChipLabel("redirect:google"))
    }

    @Test
    fun `redirects are not counted as trackers`() {
        assertEquals(0, trackerCount(emptyList()))
        assertEquals(2, trackerCount(listOf("redirect:google", "utm_source", "fbclid")))
    }

    @Test
    fun `chips list trackers cut off, then unplaced, then redirects`() {
        val url = "https://example.com/?utm_source=x&id=1&gclid=y"
        val removed = listOf("redirect:google", "fbclid", "utm_source", "gclid")
        val ranges = trackerRanges(url, removed)
        assertEquals(listOf("fbclid", "redirect:google"), trackerChips(url, removed, ranges))
        val cutInGclid = url.indexOf("gclid") + 2
        assertEquals(listOf("fbclid", "redirect:google"), trackerChips(url, removed, ranges, cutInGclid))
        val cutAtGclid = url.indexOf("gclid")
        assertEquals(listOf("gclid", "fbclid", "redirect:google"), trackerChips(url, removed, ranges, cutAtGclid))
    }

    @Test
    fun `chips name everything when no tracker is marked in place`() {
        val url = "https://www.google.com/url?q=https%3A%2F%2Fexample.com&sa=D"
        assertEquals(listOf("sa", "utm_source", "redirect:google"), trackerChips(url, listOf("sa", "redirect:google", "utm_source"), emptyList()))
    }

    @Test
    fun `a repeated tracker gets one chip, named as it is in the link`() {
        val url = "https://example.com/?a=1&Fbclid=x&Fbclid=y"
        assertEquals(listOf("Fbclid"), trackerChips(url, listOf("fbclid"), trackerRanges(url, listOf("fbclid")), url.indexOf("Fbclid")))
        assertTrue(trackerChips(url, emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun `case insensitive fallback only when there is no exact match`() {
        val url = "https://example.com/?UTM_Source=x&utm_medium=y&UTM_MEDIUM=z"
        assertEquals(listOf("UTM_Source=x"), marked(url, listOf("utm_source")))
        assertEquals(listOf("utm_medium=y"), marked(url, listOf("utm_medium")))
        assertTrue(unplacedTrackers(listOf("utm_source"), trackerRanges(url, listOf("utm_source")), url).isEmpty())
    }

    @Test
    fun `clean path drops scheme and host`() {
        assertNull(cleanPath("https://x.com/"))
        assertNull(cleanPath("https://x.com"))
        assertEquals("/?a=1", cleanPath("https://x.com/?a=1"))
        assertEquals("/watch?v=1#t=2", cleanPath("https://www.youtube.com/watch?v=1#t=2"))
        assertEquals("/a/b", cleanPath("HTTP://example.com:8080/a/b"))
        assertNull(cleanPath("not a link"))
    }

    @Test
    fun `link host drops www and port`() {
        assertEquals("example.com", linkHost("https://WWW.Example.com:8080/path"))
        assertEquals("m.youtube.com", linkHost("http://m.youtube.com?v=1"))
        assertNull(linkHost("ftp://example.com"))
    }

    @Test
    fun `link host reads past leading spaces`() {
        assertEquals("example.com", linkHost(" \nhttps://example.com/a"))
        assertNull(linkHost("see https://example.com/a"))
    }

    @Test
    fun `host changed only when the link goes to another site`() {
        assertTrue(hostChanged("https://www.google.com/url?q=x", "https://example.com/"))
        assertTrue(hostChanged("  https://x.com/a", "https://fixupx.com/a"))
        assertFalse(hostChanged("https://www.Example.com/a?si=1", "http://example.com/a"))
        assertFalse(hostChanged("  https://example.com/a?si=1", "https://example.com/a"))
        assertFalse(hostChanged("not a link", "https://example.com/"))
    }

    @Test
    fun `query names are listed in order, each once`() {
        assertEquals(listOf("a", "b", "c"), queryNames("https://x.com/p?a=1&b=2&a=3&c"))
    }

    @Test
    fun `query names stop at the fragment`() {
        assertEquals(listOf("v"), queryNames("https://x.com/p?v=1#t=30"))
        assertEquals(emptyList<String>(), queryNames("https://x.com/#/route?x=1"))
    }

    @Test
    fun `no query or a bare question mark has no names`() {
        assertEquals(emptyList<String>(), queryNames("https://x.com/p"))
        assertEquals(emptyList<String>(), queryNames("https://x.com/p?"))
        assertEquals(emptyList<String>(), queryNames("https://x.com/p?&&=1"))
    }
}
