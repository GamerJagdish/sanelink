package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.DomainSwap

/**
 * Everything the custom rule editor lets you change, as typed. Two snapshots compare equal
 * exactly when nothing was edited (strings as stored, trackers as an ordered list).
 */
data class CustomRuleFields(
    val simple: Boolean,
    val name: String,
    val website: String,
    val swapTo: String,
    val params: List<String>,
    val keepBuiltIn: Boolean,
    val urlPattern: String,
    val rewritePattern: String,
    val rewriteReplacement: String
) {
    /** The website, once it's a usable one. */
    val site: String? get() = DomainSwapper.normalizeDomain(website)

    /** The site to open on, once it makes a swap with [site]. */
    val target: String? get() = DomainSwapper.normalizeDomain(swapTo)?.takeIf { site != null && it != site }

    /** The name the rule gets while none is typed: it follows the website and "Open on". */
    val autoName: String? get() = CustomRuleDraft.autoName(site, target)

    /**
     * [name] as shown and saved. The regex form fills in the automatic one, and until another is
     * typed it says what the pattern and the rewrite do now, not what they did at the switch.
     */
    val currentName: String
        get() {
            // Exactly equal: a space typed after it is the start of a name of your own
            if (simple || name.isBlank() || name != autoName) return name
            val from = siteOfPattern(urlPattern) ?: site
            val swap = SwapRewrite.parse(rewritePattern, rewriteReplacement)?.takeIf { it.from == from }
            return CustomRuleDraft.autoName(from, swap?.to) ?: name
        }

    /**
     * These fields in the regex form: the website and "Open on" written out as the pattern and
     * the rewrite that do the same. A pattern or rewrite of your own from before stays.
     */
    fun toRegex(): CustomRuleFields {
        val from = site
        val to = target
        if (!simple || from == null) return copy(simple = false)
        val carried = if (to != null && rewritePattern.isBlank() && rewriteReplacement.isBlank()) SwapRewrite.of(from, to) else null
        return copy(
            simple = false,
            name = name.ifBlank { autoName.orEmpty() },
            urlPattern = urlPattern.ifBlank { DomainSwapper.urlPatternFor(from) },
            rewritePattern = carried?.first ?: rewritePattern,
            rewriteReplacement = carried?.second ?: rewriteReplacement
        )
    }

    /**
     * These fields in the simple form: what [toRegex] wrote out goes back to being the website and
     * "Open on". A pattern or rewrite of your own has no place there, so it waits in the regex form.
     */
    fun toSimple(): CustomRuleFields {
        if (simple) return this
        val patternSite = siteOfPattern(urlPattern)
        val from = patternSite ?: site
        val swap = SwapRewrite.parse(rewritePattern, rewriteReplacement)?.takeIf { it.from == from }
        val next = copy(
            simple = true,
            website = if (from == null || from == site) website else from,
            swapTo = when {
                swap != null -> if (swap.to == target) swapTo else swap.to
                // It was written out, then cleared. (A rewrite of your own may have kept it from
                // being written out at all, so then what was typed stays.)
                target != null && rewritePattern.isBlank() && rewriteReplacement.isBlank() -> ""
                else -> swapTo
            },
            urlPattern = if (patternSite != null) "" else urlPattern,
            rewritePattern = if (swap != null) "" else rewritePattern,
            rewriteReplacement = if (swap != null) "" else rewriteReplacement
        )
        // The regex form needs a name, so the automatic one was filled in there
        val automatic = name.trim() == autoName || name.trim() == next.autoName
        return if (automatic) next.copy(name = "") else next
    }

    /** The regex form shows a pattern or rewrite of your own, which a patch on a built-in rule can't hold. */
    val hasOwnRegex: Boolean
        get() = !simple && toSimple().run { urlPattern.isNotBlank() || rewritePattern.isNotBlank() || rewriteReplacement.isNotBlank() }

    companion object {
        /** The site [pattern] was written out for by [DomainSwapper.urlPatternFor], or null for a pattern of your own. */
        private fun siteOfPattern(pattern: String): String? =
            DomainSwapper.normalizeDomain(pattern.substringAfter("\\Q", "").substringBefore("\\E"))
                ?.takeIf { DomainSwapper.urlPatternFor(it) == pattern.trim() }

        /**
         * The fields the editor opens with for [rule] (null for a new rule): rules made in simple
         * mode (and new ones) open in simple mode, regex rules in regex mode, and new rules keep
         * built-in cleaning.
         */
        fun of(rule: CustomRule?): CustomRuleFields {
            val site = rule?.matchDomain.orEmpty()
            val target = rule?.swapToDomain.orEmpty()
            val sitePattern = rule != null && site.isNotEmpty() && rule.urlPattern == DomainSwapper.urlPatternFor(site)
            // A swap on a pattern of your own was saved from the regex form
            val simple = rule == null || (rule.matchDomain != null && (sitePattern || target.isBlank()))
            val swap = if (!simple && site.isNotBlank() && target.isNotBlank()) SwapRewrite.of(site, target) else null
            return CustomRuleFields(
                simple = simple,
                // An automatic name was never typed, so it keeps following the fields
                name = rule?.name?.takeUnless { simple && it == CustomRuleDraft.autoName(site, target.ifBlank { null }) } ?: "",
                website = site.ifEmpty { siteOfPattern(rule?.urlPattern.orEmpty()).orEmpty() },
                swapTo = target,
                params = rule?.stripParameters ?: emptyList(),
                keepBuiltIn = rule?.keepBuiltInCleaning ?: true,
                // The simple form's own pattern is written out by the switch to regex
                urlPattern = if (rule == null || sitePattern) "" else rule.urlPattern,
                rewritePattern = swap?.first ?: rule?.rewritePattern ?: "",
                rewriteReplacement = swap?.second ?: rule?.rewriteReplacement ?: ""
            )
        }
    }
}

/**
 * A site swap written out as the regex form's Find and Replace with: the same hosts as
 * [DomainSwapper] (the site and its www., m. and mobile. aliases), the rest of the link kept.
 * Left as written it's still saved as the swap, because a swap runs after built-in cleaning. A
 * rewrite runs before it, so the built-in rules wouldn't know the site and would leave its trackers.
 */
object SwapRewrite {
    private const val FIND_START = "^(https?://(?:[^/?#@]*@)?)(?:www\\.|m\\.|mobile\\.)?"
    private const val FIND_END = "(?=[:/?#]|$)"

    /** What goes in Find and in Replace with to open [site]'s links on [target]. */
    fun of(site: String, target: String): Pair<String, String> = Pair(
        FIND_START + site.replace(".", "\\.") + FIND_END,
        // The backslash keeps a site like 9gag.com from reading as group 19
        "$1" + (if (target.first().isDigit()) "\\" else "") + target
    )

    /** The swap these two fields write out, or null when they're a rewrite of your own. */
    fun parse(find: String, replace: String): DomainSwap? {
        val site = find.trim().removeSurrounding(FIND_START, FIND_END).replace("\\.", ".")
        val target = replace.trim().removePrefix("$1").removePrefix("\\")
        val usable = site != target && listOf(site, target).all { DomainSwapper.normalizeDomain(it) == it }
        return if (usable && of(site, target) == Pair(find.trim(), replace.trim())) DomainSwap(site, target) else null
    }
}

/** Builds the [CustomRule] the editor saves, or a looser one for its live test. */
object CustomRuleDraft {

    /** The name of a rule for [domain] that opens on [target] (null to stay there), until one is typed. */
    fun autoName(domain: String?, target: String?): String? =
        if (domain != null && target != null) "$domain → $target" else domain

    /**
     * The rule for these fields. [domain] is the normalized website (null when it isn't one) and
     * [target] the site to open on, only when that swap is valid.
     *
     * With [forPreview] off this is exactly what the editor saves; null when it couldn't be
     * saved. With [forPreview] on it only needs a site (simple) or a valid pattern (regex): the
     * name may be blank, a rule that changes nothing is fine, and a broken rewrite is left out,
     * so the live test can run while the rule is still being written.
     */
    fun build(
        simple: Boolean,
        id: String,
        name: String,
        domain: String?,
        target: String?,
        params: List<String>,
        keepBuiltIn: Boolean,
        urlPattern: String,
        rewritePattern: String,
        rewriteReplacement: String,
        isEnabled: Boolean,
        forPreview: Boolean
    ): CustomRule? {
        if (simple) {
            if (domain == null) return null
            return CustomRule(
                id = id,
                name = name.trim().ifBlank { autoName(domain, target) ?: domain },
                urlPattern = DomainSwapper.urlPatternFor(domain),
                stripParameters = params.toList(),
                matchDomain = domain,
                swapToDomain = target,
                keepBuiltInCleaning = keepBuiltIn,
                isEnabled = isEnabled
            )
        }
        val patternBroken = urlPattern.isBlank() || CustomRuleValidator.regexError(urlPattern) != null
        val rewriteBroken = CustomRuleValidator.rewriteError(rewritePattern, rewriteReplacement) != null
        if (patternBroken) return null
        if (!forPreview && (name.isBlank() || rewriteBroken)) return null
        val swap = SwapRewrite.parse(rewritePattern, rewriteReplacement)
        val keepRewrite = swap == null && !(forPreview && rewriteBroken)
        return CustomRule(
            id = id,
            name = name.trim(),
            urlPattern = urlPattern.trim(),
            stripParameters = params.toList(),
            rewritePattern = if (keepRewrite) rewritePattern.trim().ifBlank { null } else null,
            rewriteReplacement = if (keepRewrite) rewriteReplacement.trim().ifBlank { null } else null,
            matchDomain = swap?.from,
            swapToDomain = swap?.to,
            keepBuiltInCleaning = keepBuiltIn,
            isEnabled = isEnabled
        )
    }
}
