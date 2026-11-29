package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import java.util.concurrent.ConcurrentHashMap

/**
 * Read-only lookups over the rule set for search and explanation UI: which providers apply to
 * a link, which parameter rules a token hits, how many links each provider covers.
 *
 * Covers every provider, including ones the user disabled, so the answers never depend on
 * enable state. Regexes are compiled on first use; build it on a background dispatcher and
 * query it from there. All lookups are safe to call from several threads.
 */
class RuleIndex(data: ClearUrlsData) {

    private class ParamRule(val source: String, val regex: Regex?, val literal: Boolean)

    private val providerRules = data.providers

    /** All providers that compile, with `globalRules` last. */
    private val matchers: List<ProviderMatcher> by lazy {
        val all = providerRules.mapNotNull { (id, rule) -> ProviderMatcher.from(id, rule) }
        all.filter { it.name != GLOBAL_RULES } + all.filter { it.name == GLOBAL_RULES }
    }

    /** Param rules by provider id (same order as [matchers]), keeping each rule's source text. */
    private val paramRules: List<Pair<String, List<ParamRule>>> by lazy {
        val ids = providerRules.keys.filter { it != GLOBAL_RULES } +
            providerRules.keys.filter { it == GLOBAL_RULES }
        ids.map { id ->
            val rule = providerRules.getValue(id)
            id to (rule.rules + rule.referralMarketing).distinct().map { source ->
                ParamRule(source, compileParamRule(source), source.none { it in REGEX_META })
            }
        }
    }

    private val customPatterns = ConcurrentHashMap<String, Regex>()

    /** Ids of providers that apply to [url] (bare hosts accepted), `globalRules` last. */
    fun providersFor(url: String): List<String> {
        val link = normalize(url) ?: return emptyList()
        return matchers.filter { it.appliesTo(link) }.map { it.name }
    }

    /**
     * Provider id to the parameter rules (rules and referralMarketing) that [token] hits: rules
     * that match the whole token as the sanitizer would, and plain-text rules (no regex
     * metacharacters) that contain it, ignoring case.
     */
    fun paramHits(token: String): Map<String, List<String>> {
        val t = token.trim()
        if (t.isEmpty()) return emptyMap()
        val hits = LinkedHashMap<String, List<String>>()
        for ((id, rules) in paramRules) {
            val matched = rules.filter { rule ->
                rule.regex?.matches(t) == true || (rule.literal && rule.source.contains(t, ignoreCase = true))
            }
            if (matched.isNotEmpty()) hits[id] = matched.map { it.source }
        }
        return hits
    }

    /**
     * Provider id to how many of [urls] it applies to, without `globalRules`. Providers that
     * apply to none are left out.
     */
    fun matchCounts(urls: List<String>): Map<String, Int> {
        // An entry may be shared text with words around its link ("Look at https://…"): every
        // link in it counts, each provider once per entry, as the sanitizer would have seen them
        val entries = urls.map { text ->
            UrlSanitizer.urlsIn(text).ifEmpty { listOfNotNull(normalize(text)) }
        }
        val counts = LinkedHashMap<String, Int>()
        for (matcher in matchers) {
            if (matcher.name == GLOBAL_RULES) continue
            val n = entries.count { links -> links.any(matcher::appliesTo) }
            if (n > 0) counts[matcher.name] = n
        }
        return counts
    }

    /**
     * Ids of [rules] whose URL pattern matches [url] (bare hosts accepted). Mirrors the
     * sanitizer's custom rule match (`urlPattern` compiled case-insensitively, found anywhere
     * in the link; simple-mode rules store a generated `urlPattern` from their domain), but
     * ignores whether a rule is enabled.
     */
    fun customFor(url: String, rules: List<CustomRule>): Set<String> {
        val link = normalize(url) ?: return emptySet()
        return rules.filter { rule ->
            customPattern(rule.urlPattern)?.containsMatchIn(link) == true
        }.mapTo(LinkedHashSet()) { it.id }
    }

    /** True when [q] is one http(s) link or a bare host such as `instagram.com/reel/x`. */
    fun isLink(q: String): Boolean = Companion.isLink(q)

    /** Lower-case host of [q] without a leading `www.`, or "" when there is none. */
    fun hostOf(q: String): String = Companion.hostOf(q)

    private fun customPattern(pattern: String): Regex? {
        customPatterns[pattern]?.let { return it }
        val compiled = compileOrNull(pattern) ?: return null
        return customPatterns.putIfAbsent(pattern, compiled) ?: compiled
    }

    companion object {
        private const val GLOBAL_RULES = UrlSanitizer.GLOBAL_RULES
        private const val REGEX_META = "\\^$.|?*+()[]{}"
        private val WHITESPACE = Regex("\\s")

        fun isLink(q: String): Boolean {
            val t = q.trim()
            if (t.isEmpty() || WHITESPACE.containsMatchIn(t)) return false
            // "https://" alone (mid-typing) has no host yet: still a plain search
            if (hostOf(t).isEmpty()) return false
            return t.startsWith("http://", ignoreCase = true) ||
                t.startsWith("https://", ignoreCase = true) ||
                UrlSanitizer.BARE_HOST.containsMatchIn(t)
        }

        fun hostOf(q: String): String {
            val link = normalize(q) ?: return ""
            val authority = link.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
            return authority.substringAfterLast('@').substringBefore(':').lowercase().removePrefix("www.")
        }

        /** [q] as an absolute http(s) URL, the way the sanitizer completes bare hosts; else null. */
        private fun normalize(q: String): String? {
            val t = q.trim()
            return when {
                t.isEmpty() -> null
                UrlSanitizer.HTTP_SCHEME.containsMatchIn(t) -> t
                t.startsWith("//") -> "https:$t"
                UrlSanitizer.BARE_HOST.containsMatchIn(t) -> "https://$t"
                else -> null
            }
        }
    }
}
