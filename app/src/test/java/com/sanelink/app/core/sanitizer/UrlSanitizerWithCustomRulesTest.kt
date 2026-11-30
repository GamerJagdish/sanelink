package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** [UrlSanitizer.withCustomRules] must clean exactly like a sanitizer built from scratch. */
class UrlSanitizerWithCustomRulesTest {

    private val data: ClearUrlsData by lazy {
        val rulesFile = File("../rules/rules.json").let { if (it.exists()) it else File("rules/rules.json") }
        Json { ignoreUnknownKeys = true }.decodeFromString<ClearUrlsData>(rulesFile.readText())
    }

    private val urls = listOf(
        "https://example.com/blog?utm_source=newsletter&utm_medium=email&utm_campaign=winter_sale&article_id=42&fbclid=IwAR123",
        "https://www.amazon.com/dp/B08N5WRWNW?tag=affiliate-20&keywords=gadget&qid=1600000000&ref_=sr_1_1",
        "https://www.amazon.com/dp/B08N5WRWNW?custom_tracker=bad&tag=keep_my_creator_affiliate",
        "https://www.google.com/url?q=https%3A%2F%2Fexample.com%2Ftrending%3Futm_source%3Dgoogle_search&sa=D&sntz=1",
        "https://out.reddit.com/url?url=https%3A%2F%2Fdeveloper.android.com%2F%3Ffbclid%3D123",
        "https://www.reddit.com/r/Android/comments/12345/great_post/?utm_source=share&share_id=abc987&rdt=456",
        "https://twitter.com/jack/status/20?s=20&t=487abcdef123",
        "https://developer.android.com/reference/kotlin/androidx/compose/runtime/Composable"
    )

    private val ruleSets: List<List<CustomRule>> = listOf(
        emptyList(),
        listOf(
            CustomRule(
                id = "reddit_redlib",
                name = "Reddit to Redlib",
                urlPattern = "^https?://(?:www\\.)?reddit\\.com",
                stripParameters = listOf("utm_source", "share_id", "rdt", "correlation_id"),
                rewritePattern = "^https?://(?:www\\.)?reddit\\.com/(.*)",
                rewriteReplacement = "https://redlib.catsarch.com/$1"
            )
        ),
        listOf(
            CustomRule(
                id = "amazon_only",
                name = "Amazon",
                urlPattern = DomainSwapper.urlPatternFor("amazon.com"),
                stripParameters = listOf("custom_tracker"),
                matchDomain = "amazon.com",
                keepBuiltInCleaning = false
            ),
            CustomRule(
                id = "x_fixup",
                name = "X",
                urlPattern = DomainSwapper.urlPatternFor("twitter.com"),
                stripParameters = listOf("s"),
                matchDomain = "twitter.com",
                swapToDomain = "fixupx.com"
            ),
            CustomRule(id = "off", name = "Off", urlPattern = ".*", stripParameters = listOf("article_id"), isEnabled = false)
        )
    )

    @Test
    fun `swapping custom rules cleans like a fresh sanitizer`() {
        for (disabled in listOf(emptySet<String>(), setOf("amazon", "google"))) {
            val base = UrlSanitizer(data, ruleSets[1], disabled)
            for (rules in ruleSets) {
                val fresh = UrlSanitizer(data, rules, disabled)
                val swapped = base.withCustomRules(rules)
                for (url in urls) {
                    assertEquals("$url with ${rules.map { it.id }} and $disabled", fresh.sanitize(url), swapped.sanitize(url))
                }
            }
        }
    }
}
