package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.SaneLinkPatchesData
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Verifies the bundled X/Twitter patches (rules/patches.json) strip X's rotating
 * 2-character tracking parameters (Ki, Ob, Ow, l9, ...) while keeping functional ones.
 */
class TwitterPatchTest {

    private fun rulesFile(name: String) = File("../rules/$name").let {
        if (it.exists()) it else File("rules/$name")
    }

    private val sanitizer: UrlSanitizer by lazy {
        val json = Json { ignoreUnknownKeys = true }
        val base = json.decodeFromString<ClearUrlsData>(rulesFile("rules.json").readText()).providers
        val patches = json.decodeFromString<SaneLinkPatchesData>(rulesFile("patches.json").readText()).providers
        val patched = listOf("x", "twitter").associateWith { patches.getValue(it).applyTo(base.getValue(it)) }
        UrlSanitizer(ClearUrlsData(base + patched))
    }

    private fun clean(url: String) = sanitizer.sanitizeSingleUrl(url).cleanText

    @Test
    fun stripsRotatingTwoCharacterParams() {
        for (host in listOf("x.com", "www.x.com", "twitter.com", "mobile.twitter.com")) {
            val post = "https://$host/dummy/status/78437987429767546"
            assertEquals(post, clean("$post?Ki=IEfJ8JwvWBKFAY4yoFU&s=19"))
            for (name in listOf("Ob", "Ow", "l9", "9l", "zQ")) {
                assertEquals(post, clean("$post?$name=IEfJ8JwvWBKFAY4yoFU"))
            }
        }
    }

    @Test
    fun keepsFunctionalParameters() {
        for (url in listOf(
            "https://x.com/search?q=cats&f=live&pf=on&lf=on",
            "https://x.com/intent/post?text=hi&url=https%3A%2F%2Fexample.com&via=me",
            "https://platform.twitter.com/embed/Tweet.html?id=20&lang=en",
        )) assertEquals(url, clean(url))
    }

    @Test
    fun leavesSitesThatOnlyLookLikeXAlone() {
        for (url in listOf(
            "https://x.company.com/list?pg=2",
            "https://x.com.example.org/list?pg=2",
            "https://netflix.com/title/1?pg=2",
        )) assertEquals(url, clean(url))
    }
}
