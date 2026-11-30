package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.CustomRule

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
    companion object {
        /**
         * The fields the editor opens with for [rule] (null for a new rule): rules made in simple
         * mode (and new ones) open in simple mode, regex rules in regex mode, and new rules keep
         * built-in cleaning.
         */
        fun of(rule: CustomRule?): CustomRuleFields = CustomRuleFields(
            simple = rule == null || rule.matchDomain != null,
            name = rule?.name ?: "",
            website = rule?.matchDomain ?: "",
            swapTo = rule?.swapToDomain ?: "",
            params = rule?.stripParameters ?: emptyList(),
            keepBuiltIn = rule?.keepBuiltInCleaning ?: true,
            urlPattern = rule?.urlPattern ?: "",
            rewritePattern = rule?.rewritePattern ?: "",
            rewriteReplacement = rule?.rewriteReplacement ?: ""
        )
    }
}

/** Builds the [CustomRule] the editor saves, or a looser one for its live test. */
object CustomRuleDraft {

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
                name = name.trim().ifBlank { if (target != null) "$domain → $target" else domain },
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
        val keepRewrite = !(forPreview && rewriteBroken)
        return CustomRule(
            id = id,
            name = name.trim(),
            urlPattern = urlPattern.trim(),
            stripParameters = params.toList(),
            rewritePattern = if (keepRewrite) rewritePattern.trim().ifBlank { null } else null,
            rewriteReplacement = if (keepRewrite) rewriteReplacement.trim().ifBlank { null } else null,
            keepBuiltInCleaning = keepBuiltIn,
            isEnabled = isEnabled
        )
    }
}
