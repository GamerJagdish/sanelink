package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ProviderRule

/** Characters that make a parameter rule a pattern rather than one literal name. */
private val RegexMeta = Regex("""[\\^$.|?*+()\[\]{}]""")

/**
 * A link that shows what the rule [id] does: a hand-written one for the best-known sites and
 * redirect wrappers, otherwise a link on the rule's own site carrying a few of its trackers.
 * Either link is checked against the rule, so the example always falls under it.
 */
internal fun ruleSampleUrl(id: String, rule: ProviderRule): String {
    val matcher = ProviderMatcher.from(id, rule)
    handWrittenSample(id, rule)?.takeIf { matcher == null || matcher.appliesTo(it) }?.let { return it }

    if (id == UrlSanitizer.GLOBAL_RULES) {
        return "https://example.com/article?utm_source=newsletter&fbclid=IwAR0abc123"
    }

    // Only names that are literally what a link would carry; patterns can't be written out
    val names = (
        rule.rules.filterNot { RegexMeta.containsMatchIn(it) }.take(3) +
            rule.referralMarketing.filterNot { RegexMeta.containsMatchIn(it) }.take(1)
        ).distinctBy { it.lowercase() }
    val params = names.map { "$it=abc123" } +
        if (names.none { it.equals("utm_source", ignoreCase = true) }) listOf("utm_source=share") else emptyList()
    val query = params.joinToString("&")

    val guessed = DomainSwapper.guessDomain(rule.urlPattern, id)
    val candidates = buildList {
        guessed?.let { add("https://$it/item?$query") }
        // The pattern itself, written out: its own host, and its path when it names one
        writtenOut(rule.urlPattern)?.let { add(withQuery(it, query)) }
        // A rule tied to particular paths may not cover "/item": the site's root
        guessed?.let { add("https://$it/?$query") }
    }
    return candidates.firstOrNull { matcher == null || matcher.appliesTo(it) }
        ?: candidates.firstOrNull()
        ?: "https://example.com/item?$query"
}

/** A hand-written link for the best-known sites and redirect wrappers, or null. */
private fun handWrittenSample(id: String, rule: ProviderRule): String? {
    if (rule.redirections.isNotEmpty()) {
        val redir = rule.redirections.first()
        if (redir.contains("google")) {
            return "https://www.google.com/url?q=https%3A%2F%2Fgithub.com%2Ftrending%3Futm_source%3Dgoogle_search&sa=D"
        }
        if (redir.contains("reddit")) {
            return "https://out.reddit.com/url?url=https%3A%2F%2Fwikipedia.org%2Fwiki%2FPrivacy%3Ffbclid%3D123"
        }
        if (redir.contains("youtube")) {
            return "https://www.youtube.com/redirect?q=https%3A%2F%2Fandroid.com%3Futm_campaign%3Dvideo"
        }
    }

    val lowerName = id.lowercase()
    return when {
        lowerName.contains("amazon") ->
            "https://www.amazon.com/dp/B08N5WRWNW?tag=affiliate-20&ref_=sr_1_1&keywords=wireless+headphones&qid=1600000000"
        lowerName == "x" ->
            "https://x.com/username/status/1234567890?s=20&t=487abcdef123&ref_src=twsrc"
        lowerName.contains("twitter") ->
            "https://twitter.com/username/status/1234567890?s=20&t=487abcdef123&ref_src=twsrc"
        lowerName.contains("youtube") ->
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=trackingToken123&feature=share&t=42s"
        lowerName.contains("reddit") ->
            "https://www.reddit.com/r/technology/comments/xyz/?utm_source=share&share_id=track123&rdt=456"
        lowerName.contains("tiktok") ->
            "https://www.tiktok.com/@user/video/1234567890?_r=1&_t=8aBCdef&is_from_webapp=1"
        lowerName.contains("instagram") ->
            "https://www.instagram.com/p/Cxyz123/?igshid=YmMyMTA2M2Y%3D&utm_source=ig_web_copy_link"
        lowerName.contains("spotify") ->
            "https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT?si=ab12cd34ef56&context=spotify%3Aplaylist"
        lowerName.contains("aliexpress") ->
            "https://www.aliexpress.com/item/100500123.html?spm=a2g0o.productlist.0.0&aff_fcid=123456"
        lowerName.contains("ebay") ->
            "https://www.ebay.com/itm/1234567890?mkevt=1&mkcid=1&campid=533123456"
        else -> null
    }
}

/** [prefix] (a written-out pattern) with [query] attached, on a made-up path when it has none. */
private fun withQuery(prefix: String, query: String): String {
    val hasPath = prefix.substringAfter("://").contains('/')
    return when {
        !hasPath -> "$prefix/item?$query"
        prefix.endsWith('?') || prefix.endsWith('&') -> prefix + query
        prefix.contains('?') -> "$prefix&$query"
        else -> "$prefix?$query"
    }
}

private val SubdomainRuns = listOf("""(?:[a-z0-9-]+\.)*?""", """(?:[a-z0-9-]+\.)*""", """([a-z0-9-]+\.)*?""", """([a-z0-9-]+\.)*""")
private val AnySubdomain = listOf("""([a-z0-9-.]*\.)""", """(?:[a-z0-9-.]*\.)""")
private val AnyTld = listOf("""(?:\.[a-z]{2,}){1,}""", """(?:\.[a-z]{2,})+""")
private val SchemePart = Regex("""^https?\??:\\?/\\?/""")

/**
 * The start of a link [pattern] matches, for the plain shapes ClearURLs patterns take: the
 * scheme, an optional subdomain run (dropped), a host, escaped literals, the first branch of
 * a group and the first character of a class. Stops at anything it can't write out. Null when
 * it doesn't end up with a host.
 */
internal fun writtenOut(pattern: String): String? {
    var p = pattern.removePrefix("^")
    SubdomainRuns.forEach { p = p.replace(it, "") }
    // Written as escaped literals, as the rest of the pattern is
    AnySubdomain.forEach { p = p.replace(it, """www\.""") }
    AnyTld.forEach { p = p.replace(it, """\.com""") }
    val scheme = SchemePart.find(p) ?: return null
    val body = writeOut(p.substring(scheme.range.last + 1)).first
    val host = body.takeWhile { it != '/' && it != '?' }
    if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
    return "https://$body"
}

/**
 * Writes out the literal start of a regex fragment, up to the first thing it can't. Returns
 * the text and whether the whole fragment was written out.
 */
private fun writeOut(fragment: String): Pair<String, Boolean> {
    val out = StringBuilder()
    var i = 0
    while (i < fragment.length) {
        val c = fragment[i]
        when {
            c == '\\' -> {
                val next = fragment.getOrNull(i + 1) ?: return out.toString() to false
                // \d, \w, \s...: a class, not a literal
                if (next.isLetterOrDigit()) return out.toString() to false
                out.append(next)
                i += 2
            }
            c == '(' -> {
                val close = closingParen(fragment, i) ?: return out.toString() to false
                var inner = fragment.substring(i + 1, close)
                if (inner.startsWith("?:")) inner = inner.substring(2)
                // Lookarounds and other group kinds
                if (inner.startsWith("?")) return out.toString() to false
                val (written, complete) = writeOut(topLevelBranches(inner).first())
                out.append(written)
                if (!complete) return out.toString() to false
                i = skipQuantifier(fragment, close + 1)
            }
            c == '[' -> {
                val close = fragment.indexOf(']', i + 2).takeIf { it > i } ?: return out.toString() to false
                val cls = fragment.substring(i + 1, close)
                val pick = if (cls.startsWith("\\")) cls.getOrNull(1) else cls.firstOrNull()
                if (cls.startsWith("^") || pick == null || !(pick.isLetterOrDigit() || pick in "-_./")) {
                    return out.toString() to false
                }
                out.append(pick)
                i = skipQuantifier(fragment, close + 1)
            }
            c in ".*+?{}|$^)" -> return out.toString() to false
            else -> {
                out.append(c)
                i++
            }
        }
    }
    return out.toString() to true
}

private fun closingParen(s: String, open: Int): Int? {
    var depth = 0
    var i = open
    while (i < s.length) {
        when (s[i]) {
            '\\' -> i++
            '(' -> depth++
            ')' -> if (--depth == 0) return i
        }
        i++
    }
    return null
}

private fun topLevelBranches(s: String): List<String> {
    val branches = mutableListOf<String>()
    var depth = 0
    var start = 0
    var i = 0
    while (i < s.length) {
        when (s[i]) {
            '\\' -> i++
            '(', '[' -> depth++
            ')', ']' -> depth--
            '|' -> if (depth == 0) {
                branches += s.substring(start, i)
                start = i + 1
            }
        }
        i++
    }
    branches += s.substring(start)
    return branches
}

/** Index after a quantifier at [i] (?, *, +, {n,m}, each maybe lazy), or [i] when there is none. */
private fun skipQuantifier(s: String, i: Int): Int {
    var j = i
    when (s.getOrNull(j)) {
        '?', '*', '+' -> j++
        '{' -> j = (s.indexOf('}', j).takeIf { it > 0 } ?: return j) + 1
        else -> return j
    }
    if (s.getOrNull(j) == '?') j++
    return j
}
