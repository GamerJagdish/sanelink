package com.sanelink.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ClearUrlsData(
    val providers: Map<String, ProviderRule> = emptyMap()
)

@Serializable
data class ProviderRule(
    val urlPattern: String = "",
    val rules: List<String> = emptyList(),
    val referralMarketing: List<String> = emptyList(),
    val rawRules: List<String> = emptyList(),
    val exceptions: List<String> = emptyList(),
    val redirections: List<String> = emptyList(),
    /** SaneLink extension: open matching links on an alternative frontend domain. */
    val frontendSwaps: List<DomainSwap> = emptyList(),
    /**
     * SaneLink extension: parameter names the user keeps on this provider's links, even where
     * another rule (globalRules, or one of this provider's patterns) would strip them.
     */
    val keptParams: List<String> = emptyList()
)

/**
 * Plain-domain frontend swap, e.g. `instagram.com` → `oginstagram.com`. No regex involved;
 * see [com.sanelink.app.core.sanitizer.DomainSwapper].
 */
@Serializable
data class DomainSwap(
    val from: String,
    val to: String
)

/**
 * Patch specification to extend, override, or remove ClearURLs provider rules.
 */
@Serializable
data class ProviderPatch(
    val urlPattern: String? = null,
    val addRules: List<String> = emptyList(),
    val removeRules: List<String> = emptyList(),
    val addRawRules: List<String> = emptyList(),
    val removeRawRules: List<String> = emptyList(),
    val addReferralMarketing: List<String> = emptyList(),
    val removeReferralMarketing: List<String> = emptyList(),
    val addExceptions: List<String> = emptyList(),
    val removeExceptions: List<String> = emptyList(),
    val addRedirections: List<String> = emptyList(),
    val removeRedirections: List<String> = emptyList(),
    val removeProvider: Boolean = false
) {
    /** [rule] with this patch on top. A site ClearURLs doesn't have starts from an empty rule. */
    fun applyTo(rule: ProviderRule): ProviderRule = rule.copy(
        urlPattern = urlPattern ?: rule.urlPattern,
        rules = (rule.rules + addRules).filterNot { it in removeRules }.distinct(),
        rawRules = (rule.rawRules + addRawRules).filterNot { it in removeRawRules }.distinct(),
        referralMarketing = (rule.referralMarketing + addReferralMarketing).filterNot { it in removeReferralMarketing }.distinct(),
        exceptions = (rule.exceptions + addExceptions).filterNot { it in removeExceptions }.distinct(),
        redirections = (rule.redirections + addRedirections).filterNot { it in removeRedirections }.distinct()
    )
}

/**
 * Bundled official SaneLink patches file format (patches.json).
 */
@Serializable
data class SaneLinkPatchesData(
    val version: Int = 1,
    val description: String = "SaneLink official overrides and extensions on top of ClearURLs",
    val providers: Map<String, ProviderPatch> = emptyMap()
)

/**
 * User-created in-app patch to customize what is stripped or kept for a specific provider.
 */
@Serializable
data class UserPatch(
    val providerId: String,
    val isEnabled: Boolean = true,
    val addedRules: List<String> = emptyList(),
    val removedRules: List<String> = emptyList(),
    /** Open this site's links on another domain after trackers are stripped. */
    val frontendSwaps: List<DomainSwap> = emptyList()
) {
    /** [rule] with this patch on top. Kept parameters stay on the link whatever else matches them. */
    fun applyTo(rule: ProviderRule): ProviderRule = rule.copy(
        rules = (rule.rules + addedRules).filterNot { it in removedRules }.distinct(),
        // "Kept" parameters can come from either list; the patch editor shows both.
        referralMarketing = rule.referralMarketing.filterNot { it in removedRules },
        frontendSwaps = (frontendSwaps + rule.frontendSwaps).distinct(),
        keptParams = (rule.keptParams + removedRules).distinct()
    )
}

@Serializable
data class CustomRule(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val urlPattern: String,
    val stripParameters: List<String> = emptyList(),
    val rewritePattern: String? = null,
    val rewriteReplacement: String? = null,
    val isEnabled: Boolean = true,
    /**
     * The plain domain this rule applies to ("reddit.com"). A Simple rule's [urlPattern] is
     * generated from it; a Regex rule has it only next to [swapToDomain], for its site swap.
     */
    val matchDomain: String? = null,
    /** Open matching links on this domain instead ("redlib.catsarch.com"). */
    val swapToDomain: String? = null,
    /**
     * When true, built-in (ClearURLs + patch) cleaning still runs after this rule. Defaults to
     * false so rules saved before this option existed keep their "custom rule wins" behaviour.
     */
    val keepBuiltInCleaning: Boolean = false
)

/**
 * These rules with a new id for each one that repeats an earlier rule's, since lists and edits
 * find a rule by its id. The new id is the old one with a number ("abc#2"), never a random one,
 * so reading the same rules again gives the same ids.
 */
fun List<CustomRule>.withDistinctIds(): List<CustomRule> {
    val taken = mapTo(HashSet()) { it.id }
    if (taken.size == size) return this
    val seen = HashSet<String>()
    return map { rule ->
        if (seen.add(rule.id)) return@map rule
        rule.copy(id = generateSequence(2) { it + 1 }.map { "${rule.id}#$it" }.first(taken::add))
    }
}

data class SanitizerResult(
    val cleanText: String,
    val removedParameters: List<String> = emptyList(),
    val wasModified: Boolean = false
)

data class SanitizationStats(
    val linksCleaned: Long = 0,
    val trackersRemoved: Long = 0
)
