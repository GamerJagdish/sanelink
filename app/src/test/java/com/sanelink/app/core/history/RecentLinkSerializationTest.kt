package com.sanelink.app.core.history

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentLinkSerializationTest {

    // Same settings as AppPreferences: defaults are left out unless a field asks otherwise
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `time and id are written even when saved in the same millisecond`() {
        repeat(500) {
            val link = RecentLink(original = "https://example.com/?utm_source=x", clean = "https://example.com/", source = CleanSource.AUTO)
            val encoded = json.encodeToString(link)
            assertTrue(encoded, "\"timestamp\"" in encoded)
            assertTrue(encoded, "\"id\"" in encoded)
            assertEquals(link, json.decodeFromString<RecentLink>(encoded))
        }
    }

    @Test
    fun `old time survives a save and load`() {
        val link = RecentLink(id = "a", original = "o", clean = "c", source = CleanSource.SHARE, timestamp = 1_000L)
        val back = json.decodeFromString<List<RecentLink>>(json.encodeToString(listOf(link)))
        assertEquals(1_000L, back.single().timestamp)
    }
}
