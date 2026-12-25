package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.ProviderRule

/**
 * One ClearURLs provider with its regexes compiled. Follows ClearURLs semantics: the provider
 * applies only where [pattern] matches and none of its [exceptions] do.
 */
internal class ProviderMatcher(
    val name: String,
    val pattern: Regex,
    val exceptions: List<Regex>,
    val redirections: List<Regex>,
    val rawRules: List<Regex>,
    /** Parameter rules (rules + referralMarketing), each anchored as `^(?:rule)$`. */
    val paramRules: List<Regex>,
    val frontendSwaps: List<DomainSwap>,
    /** Every site [pattern] names, so a swap covers all of them (see [DomainSwapper.guessDomains]). */
    val swapSites: List<String>,
    /** Lower-cased parameter names the user keeps on this provider's links (plain names only). */
    val keptNames: Set<String> = emptySet()
) {
    fun appliesTo(url: String): Boolean =
        pattern.containsMatchIn(url) && exceptions.none { it.containsMatchIn(url) }

    companion object {
        /** Compiles [rule] under [name]; null when its `urlPattern` is blank or invalid. */
        fun from(name: String, rule: ProviderRule): ProviderMatcher? {
            val pattern = compileOrNull(rule.urlPattern) ?: return null
            return ProviderMatcher(
                name = name,
                pattern = pattern,
                exceptions = rule.exceptions.mapNotNull(::compileOrNull),
                redirections = rule.redirections.mapNotNull(::compileOrNull),
                rawRules = rule.rawRules.mapNotNull(::compileOrNull),
                paramRules = (rule.rules + rule.referralMarketing).mapNotNull(::compileParamRule),
                frontendSwaps = rule.frontendSwaps,
                swapSites = if (rule.frontendSwaps.isEmpty()) emptyList() else DomainSwapper.guessDomains(rule.urlPattern),
                // A kept pattern rule is just dropped from the rules; only plain names are kept outright
                keptNames = rule.keptParams.filter(::isPlainName).map { it.lowercase() }.toSet()
            )
        }
    }
}

/** Compiles [pattern] case-insensitively; null when blank or not a valid regex. */
internal fun compileOrNull(pattern: String?): Regex? {
    if (pattern.isNullOrBlank()) return null
    return try {
        Regex(pattern, RegexOption.IGNORE_CASE)
    } catch (_: Exception) {
        null
    }
}

/** Whether a parameter [rule] is one plain name rather than a pattern. */
internal fun isPlainName(rule: String): Boolean = rule.none { it in REGEX_META }

private const val REGEX_META = "\\^$.|?*+()[]{}"

/** A parameter rule must match the whole parameter name, as in ClearURLs. */
internal fun compileParamRule(rule: String): Regex? = compileOrNull("^(?:$rule)$")
