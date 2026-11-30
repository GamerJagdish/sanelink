package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.SanitizerResult
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

/**
 * Cleans URLs using, in priority order: user custom rules, then the built-in ClearURLs
 * providers (with bundled and user patches already merged in by the repository).
 *
 * Follows ClearURLs semantics: a provider (its redirections, raw rules and parameter rules)
 * only applies when its `urlPattern` matches and none of its `exceptions` do. The catch-all
 * `globalRules` provider obeys its own exceptions too.
 *
 * All regexes are compiled once per instance; build a new instance when rules change, or use
 * [withCustomRules] to swap only the custom rules while keeping the compiled providers.
 */
class UrlSanitizer private constructor(
    private val providers: List<ProviderMatcher>,
    private val globalProvider: ProviderMatcher?,
    private val customs: List<CompiledCustom>
) {

    constructor(
        clearUrlsData: ClearUrlsData = ClearUrlsData(),
        customRules: List<CustomRule> = emptyList(),
        disabledProviderIds: Set<String> = emptySet()
    ) : this(compileProviders(clearUrlsData, disabledProviderIds), compileCustoms(customRules))

    private constructor(compiled: List<ProviderMatcher>, customs: List<CompiledCustom>) : this(
        providers = compiled.filter { it.name != GLOBAL_RULES },
        globalProvider = compiled.firstOrNull { it.name == GLOBAL_RULES },
        customs = customs
    )

    private class CompiledCustom(
        val rule: CustomRule,
        val pattern: Regex,
        val rewrite: Regex?
    )

    /**
     * This sanitizer with [customRules] in place of its own custom rules. The built-in providers
     * are reused as compiled, so only the custom rules compile again: cheap enough for a rule
     * editor's live test on every keystroke.
     */
    fun withCustomRules(customRules: List<CustomRule>): UrlSanitizer =
        UrlSanitizer(providers, globalProvider, compileCustoms(customRules))

    /**
     * Sanitizes input text, detecting and cleaning all URLs while preserving surrounding text.
     */
    fun sanitize(input: String): SanitizerResult {
        if (input.isBlank()) {
            return SanitizerResult(cleanText = input)
        }

        val matcher = URL_IN_TEXT.matcher(input)
        val out = StringBuilder(input.length)
        val allRemovedParams = mutableListOf<String>()
        var modified = false
        var copiedUpTo = 0

        while (matcher.find()) {
            val start = matcher.start()
            val end = start + trimmedUrlLength(matcher.group())
            val originalUrl = input.substring(start, end)
            val result = sanitizeSingleUrl(originalUrl)

            out.append(input, copiedUpTo, start)
            if (result.wasModified) {
                modified = true
                allRemovedParams.addAll(result.removedParameters)
                out.append(result.cleanText)
            } else {
                out.append(originalUrl)
            }
            copiedUpTo = end
        }
        out.append(input, copiedUpTo, input.length)

        return SanitizerResult(
            cleanText = out.toString(),
            removedParameters = allRemovedParams.distinct(),
            wasModified = modified
        )
    }

    /**
     * Sanitizes a single standalone URL string.
     */
    fun sanitizeSingleUrl(rawUrl: String): SanitizerResult = sanitizeSingleUrl(rawUrl, depth = 0)

    /**
     * [sanitizeSingleUrl] that also says what each custom rule did, at any redirect depth (for a
     * rule editor's live test). With a [budget], the custom rules' own regexes read the URL
     * through it, so a runaway pattern stops with [RegexStoppedException] instead of hanging.
     */
    fun sanitizeSingleUrlTraced(rawUrl: String, budget: RegexBudget? = null): Pair<SanitizerResult, CustomRuleTrace> {
        val trace = CustomRuleTrace()
        return sanitizeSingleUrl(rawUrl, depth = 0, trace = trace, budget = budget) to trace
    }

    private fun sanitizeSingleUrl(
        rawUrl: String,
        depth: Int,
        trace: CustomRuleTrace? = null,
        budget: RegexBudget? = null
    ): SanitizerResult {
        val original = rawUrl.trim()
        var currentUrl = original
        val removedParams = mutableListOf<String>()
        fun userText(text: String): CharSequence = budget?.guard(text) ?: text

        // 1. Custom rules (priority 1). Unless a rule keeps built-in cleaning, it is the only
        //    thing applied to matching URLs.
        var stopAfterCustom = false
        // Domain swaps run last, so built-in rules still match the original domain.
        val customSwaps = mutableListOf<DomainSwap>()
        for (custom in customs) {
            if (!custom.pattern.containsMatchIn(userText(currentUrl))) continue
            val rule = custom.rule
            trace?.matched(rule.id)
            if (!rule.keepBuiltInCleaning) stopAfterCustom = true
            if (!rule.matchDomain.isNullOrBlank() && !rule.swapToDomain.isNullOrBlank()) {
                customSwaps.add(DomainSwap(rule.matchDomain, rule.swapToDomain))
            }
            if (rule.stripParameters.isNotEmpty()) {
                val names = rule.stripParameters.map { it.trim().lowercase() }.toSet()
                val (stripped, removed) = QueryStripper.strip(currentUrl) { it.lowercase() in names }
                currentUrl = stripped
                removedParams.addAll(removed)
                trace?.removed(rule.id, removed)
            }
            val rewrite = custom.rewrite
            if (rewrite != null && rewrite.containsMatchIn(userText(currentUrl))) {
                try {
                    currentUrl = rewrite.replace(userText(currentUrl), rule.rewriteReplacement!!)
                } catch (stopped: RegexStoppedException) {
                    throw stopped
                } catch (_: Exception) {
                    // Invalid group reference in the replacement: leave the URL as is
                }
            }
        }

        if (!stopAfterCustom) {
            // 2. Built-in providers that apply to this URL (pattern matches, no exception)
            val matching = providers.filter { it.appliesTo(currentUrl) }

            // 3. Redirect wrappers: unwrap and clean the target instead
            if (depth < MAX_REDIRECT_DEPTH) {
                for (provider in matching) {
                    val target = provider.redirections.firstNotNullOfOrNull { extractRedirectTarget(it, currentUrl) }
                        ?: continue
                    val nested = sanitizeSingleUrl(target, depth + 1, trace, budget)
                    val finalUrl = DomainSwapper.applyFirst(nested.cleanText, customSwaps) ?: nested.cleanText
                    return SanitizerResult(
                        cleanText = finalUrl,
                        removedParameters = (removedParams + "redirect:${provider.name}" + nested.removedParameters).distinct(),
                        wasModified = true
                    )
                }
            }

            // 4. Raw rules (path cleanup, e.g. Amazon /ref=...)
            for (provider in matching) {
                for (raw in provider.rawRules) {
                    currentUrl = currentUrl.replace(raw, "")
                }
            }

            // 5. Query parameters: global rules (unless excepted) + matching providers. A name the
            //    user keeps on a matching provider stays, whichever rule would strip it.
            val global = globalProvider?.takeIf { it.appliesTo(currentUrl) }
            val paramRules = buildList {
                global?.let { addAll(it.paramRules) }
                matching.forEach { addAll(it.paramRules) }
            }
            val kept = (listOfNotNull(global) + matching).flatMapTo(HashSet()) { it.keptNames }
            if (paramRules.isNotEmpty()) {
                val (stripped, removed) = QueryStripper.strip(currentUrl) { key ->
                    key.lowercase() !in kept && paramRules.any { it.matches(key) }
                }
                currentUrl = stripped
                removedParams.addAll(removed)
            }

            // 6. Frontend swaps: custom rules first, then built-in patches. A patch swap covers
            //    every site its provider names (youtu.be as well as youtube.com).
            val swapped = DomainSwapper.applyFirst(currentUrl, customSwaps)
                ?: matching.firstNotNullOfOrNull { DomainSwapper.applyFirst(currentUrl, it.frontendSwaps, it.swapSites) }
            if (swapped != null) currentUrl = swapped
        } else {
            DomainSwapper.applyFirst(currentUrl, customSwaps)?.let { currentUrl = it }
        }

        return SanitizerResult(
            cleanText = currentUrl,
            removedParameters = removedParams.distinct(),
            wasModified = currentUrl != original
        )
    }

    /**
     * Returns the absolute http(s) URL captured by [redirect]'s first group, or null.
     * Handles percent-encoded targets, upper-case schemes and scheme-less captures such as
     * Google AMP's `/amp/s/example.com/article`.
     */
    private fun extractRedirectTarget(redirect: Regex, url: String): String? {
        val match = redirect.find(url) ?: return null
        val captured = match.groups[1]?.value?.takeIf { it.isNotBlank() } ?: return null
        var target = safeUrlDecode(captured).trim()
        // Decoding turns '+' into spaces; a space can never be part of a working URL.
        target = target.replace(" ", "%20")
        when {
            HTTP_SCHEME.containsMatchIn(target) -> Unit
            target.startsWith("//") -> target = "https:$target"
            BARE_HOST.containsMatchIn(target) -> target = "https://$target"
            else -> return null
        }
        return target
    }

    private fun safeUrlDecode(value: String): String = try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        value
    }

    companion object {
        internal const val GLOBAL_RULES = "globalRules"

        private fun compileProviders(clearUrlsData: ClearUrlsData, disabledProviderIds: Set<String>): List<ProviderMatcher> =
            clearUrlsData.providers
                .filterKeys { it !in disabledProviderIds }
                .mapNotNull { (name, rule) -> ProviderMatcher.from(name, rule) }

        private fun compileCustoms(customRules: List<CustomRule>): List<CompiledCustom> =
            customRules.filter { it.isEnabled }.mapNotNull { custom ->
                val pattern = compileOrNull(custom.urlPattern) ?: return@mapNotNull null
                val rewrite = if (!custom.rewritePattern.isNullOrBlank() && !custom.rewriteReplacement.isNullOrBlank()) {
                    compileOrNull(custom.rewritePattern)
                } else null
                CompiledCustom(custom, pattern, rewrite)
            }
        private const val MAX_REDIRECT_DEPTH = 5

        // Detects http(s) URLs inside arbitrary text (trailing punctuation trimmed separately)
        private val URL_IN_TEXT: Pattern = Pattern.compile(
            "https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+",
            Pattern.CASE_INSENSITIVE
        )
        internal val HTTP_SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

        /** Every http(s) URL in [text], found and trimmed the same way [sanitize] finds them. */
        internal fun urlsIn(text: String): List<String> {
            val matcher = URL_IN_TEXT.matcher(text)
            val urls = mutableListOf<String>()
            while (matcher.find()) {
                urls += text.substring(matcher.start(), matcher.start() + trimmedUrlLength(matcher.group()))
            }
            return urls
        }
        internal val BARE_HOST = Regex("^[a-z0-9-]+(?:\\.[a-z0-9-]+)+(?:[:/?#]|$)", RegexOption.IGNORE_CASE)

        /**
         * Length of [match] without sentence punctuation that follows a URL in prose:
         * trailing `.,;:!?'"` and closing brackets that have no opening partner in the URL.
         */
        internal fun trimmedUrlLength(match: String): Int {
            var end = match.length
            while (end > 0) {
                val c = match[end - 1]
                val candidate = match.substring(0, end)
                val drop = when (c) {
                    '.', ',', ';', ':', '!', '?', '\'', '"' -> true
                    ')' -> candidate.count { it == ')' } > candidate.count { it == '(' }
                    ']' -> candidate.count { it == ']' } > candidate.count { it == '[' }
                    else -> false
                }
                if (!drop) break
                end--
            }
            return end
        }
    }
}

/** What the custom rules did to one URL, redirect targets included (see [UrlSanitizer.sanitizeSingleUrlTraced]). */
class CustomRuleTrace internal constructor() {
    private val matchedIds = linkedSetOf<String>()
    private val removedById = linkedMapOf<String, MutableList<String>>()

    /** Ids of the custom rules whose pattern matched the URL or a target unwrapped from it. */
    val matched: Set<String> get() = matchedIds

    /** The parameters the custom rule [ruleId] removed, as they were spelled in the URL. */
    fun removedBy(ruleId: String): List<String> = removedById[ruleId].orEmpty()

    internal fun matched(ruleId: String) {
        matchedIds += ruleId
    }

    internal fun removed(ruleId: String, params: List<String>) {
        if (params.isNotEmpty()) removedById.getOrPut(ruleId) { mutableListOf() } += params
    }
}

/**
 * Removes query parameters by plain string handling, so URLs that `java.net.URI` rejects
 * (braces, pipes, stray `%`) are still cleaned and everything else, including credentials,
 * ports and the fragment, is kept byte-for-byte.
 */
internal object QueryStripper {

    /** Returns the URL without parameters whose (raw) name matches [shouldRemove], and the removed names. */
    fun strip(url: String, shouldRemove: (String) -> Boolean): Pair<String, List<String>> {
        val hashIdx = url.indexOf('#')
        val base = if (hashIdx >= 0) url.substring(0, hashIdx) else url
        val fragment = if (hashIdx >= 0) url.substring(hashIdx) else ""
        val queryIdx = base.indexOf('?')
        if (queryIdx < 0) return url to emptyList()

        val prefix = base.substring(0, queryIdx)
        val removed = mutableListOf<String>()
        val kept = mutableListOf<String>()
        for (pair in base.substring(queryIdx + 1).split('&')) {
            if (pair.isEmpty()) continue
            val key = pair.substringBefore('=')
            if (key.isNotEmpty() && shouldRemove(key)) removed.add(key) else kept.add(pair)
        }
        if (removed.isEmpty()) return url to emptyList()

        val query = if (kept.isEmpty()) "" else "?" + kept.joinToString("&")
        return prefix + query + fragment to removed
    }
}
