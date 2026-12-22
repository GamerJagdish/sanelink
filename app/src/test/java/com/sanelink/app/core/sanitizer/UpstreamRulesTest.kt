package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards rules/rules.json when it is synced from ClearURLs: their rules run in a browser, and a
 * pattern Java's regex engine can't compile is dropped silently at runtime.
 */
class UpstreamRulesTest {

    @Test
    fun `every regex in rules json compiles`() {
        val f = File("../rules/rules.json").let { if (it.exists()) it else File("rules/rules.json") }
        val providers = Json { ignoreUnknownKeys = true }.decodeFromString<ClearUrlsData>(f.readText()).providers
        assertTrue("rules.json has no providers", providers.isNotEmpty())

        val broken = providers.flatMap { (id, rule) ->
            val patterns = listOf(rule.urlPattern) + rule.exceptions + rule.redirections + rule.rawRules
            val params = rule.rules + rule.referralMarketing
            (patterns.filter { compileOrNull(it) == null } + params.filter { compileParamRule(it) == null })
                .map { "$id: $it" }
        }
        assertTrue("Invalid patterns:\n" + broken.joinToString("\n"), broken.isEmpty())
    }
}
