package com.sanelink.app.core.sanitizer

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * Plain-language checks for the custom rule editor, so broken rules can't be saved. Text is
 * checked trimmed, as the editor saves it.
 */
object CustomRuleValidator {

    /** Error for an invalid regex, or null if it compiles. Blank counts as valid (optional fields). */
    fun regexError(pattern: String): String? {
        if (pattern.isBlank()) return null
        return try {
            Pattern.compile(pattern.trim())
            null
        } catch (e: PatternSyntaxException) {
            "Not a valid pattern: ${e.description}"
        }
    }

    /**
     * Error for a rewrite pair: both fields are needed together, the pattern must compile and
     * the replacement may only reference groups ($1, ${name}, ...) that the pattern defines.
     */
    fun rewriteError(pattern: String, replacement: String): String? {
        if (pattern.isBlank() && replacement.isBlank()) return null
        if (pattern.isBlank()) return "Add a match pattern for this replacement"
        if (replacement.isBlank()) return "Add what to replace the match with"
        regexError(pattern)?.let { return it }
        return replacementError(pattern.trim(), replacement.trim())
    }

    /**
     * Walks [replacement] the way `Matcher.replaceAll` reads it. One it can't read makes it throw
     * for every link, so the rule would quietly do nothing (or, before Android 14, lose its $).
     */
    private fun replacementError(pattern: String, replacement: String): String? {
        // A matcher only looks up group names after a match, so this one can match nothing
        val matcher = Pattern.compile("|$pattern").matcher("").apply { find() }
        val groups = matcher.groupCount()
        var i = 0
        while (i < replacement.length) {
            val next = replacement.getOrNull(i + 1)
            when (replacement[i]) {
                '\\' -> {
                    if (next == null) return "Write \\\\ to end with a plain \\"
                    i += 2
                }
                '$' -> when {
                    next != null && next in '0'..'9' -> {
                        // Only the first digit can fail: "$10" is $1 and a 0 when there is no group 10
                        if (next - '0' > groups) {
                            return "Uses \$$next but the pattern only has $groups group${if (groups == 1) "" else "s"}"
                        }
                        i += 2
                    }
                    next == '{' -> {
                        val name = replacement.substring(i + 2).substringBefore('}', "")
                        if (name.isEmpty()) return "Write a named group as \${name}"
                        val known = try {
                            matcher.group(name)
                            true
                        } catch (_: IllegalArgumentException) {
                            false
                        }
                        if (!known) return "The pattern has no group named $name"
                        i += name.length + 3
                    }
                    else -> return "Put a group number after \$, or write \\$ for a plain one"
                }
                else -> i++
            }
        }
        return null
    }

    /**
     * A simple rule does nothing if it keeps built-in cleaning but removes no parameters and
     * opens no other site. (Without built-in cleaning, an empty rule is a valid way to exclude
     * a site from cleaning.)
     */
    fun isNoOpSimpleRule(keepBuiltIn: Boolean, paramCount: Int, hasSwap: Boolean): Boolean =
        keepBuiltIn && paramCount == 0 && !hasSwap

    /**
     * The one calm line that says what a rule still needs before it can be saved, or null when
     * nothing (or a real field error, shown on the field itself) stands in the way. [swapTyped]:
     * a site to open on is typed (if it isn't a usable one, its field says so).
     */
    fun saveHint(
        simple: Boolean,
        domainValid: Boolean,
        isNoOp: Boolean,
        name: String,
        pattern: String,
        patternError: String?,
        rewriteError: String?,
        swapTyped: Boolean = false
    ): String? = when {
        simple && domainValid && isNoOp && !swapTyped -> "Add a tracker or a site to open on"
        !simple && pattern.isNotBlank() && patternError == null && rewriteError == null && name.isBlank() ->
            "Name this rule to save"
        else -> null
    }
}
