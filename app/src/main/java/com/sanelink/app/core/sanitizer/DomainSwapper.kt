package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.DomainSwap

/**
 * Regex-free "open this site on a different domain" support (alternative frontends such as
 * instagram.com → oginstagram.com, reddit.com → redlib.catsarch.com).
 *
 * Users type plain domains; everything here is literal string handling, so no regex knowledge
 * is needed and user input can never produce an invalid or catastrophic pattern.
 */
object DomainSwapper {

    /** Subdomains that are treated as the site itself and replaced by the new domain. */
    private val aliasPrefixes = listOf("www.", "m.", "mobile.")

    private val domainChars = Regex("^[a-z0-9.-]+$")

    /**
     * Turns loose user input ("https://www.Instagram.com/", "instagram.com/reel") into a bare
     * domain ("instagram.com"), or null if it isn't a usable domain.
     */
    fun normalizeDomain(input: String?): String? {
        if (input == null) return null
        var d = input.trim().lowercase()
        d = d.substringAfter("://", d)
        d = d.substringBefore('/').substringBefore('?').substringBefore('#')
        d = d.substringAfterLast('@') // drop credentials
        d = d.substringBefore(':') // drop port
        d = d.trim('.')
        for (prefix in aliasPrefixes) {
            if (d.startsWith(prefix) && d.length > prefix.length) {
                d = d.removePrefix(prefix)
                break
            }
        }
        if (d.isEmpty() || !d.contains('.') || !domainChars.matches(d)) return null
        if (d.split('.').any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return null
        return d
    }

    /**
     * Regex (for [com.sanelink.app.core.model.CustomRule.urlPattern]) matching http(s) URLs on
     * [domain] or any of its subdomains. Built from an escaped literal, never from user regex.
     */
    fun urlPatternFor(domain: String): String =
        "^https?://([^/?#@]*@)?([a-z0-9-]+\\.)*" + Regex.escape(domain) + "(?=[:/?#]|$)"

    /**
     * Applies [swap] to [url]: when the URL's host is the source domain (or its www./m./mobile.
     * alias), the host is replaced by the target domain. Path, query, fragment, port and
     * credentials are kept byte-for-byte. Other subdomains (help.instagram.com) are left alone,
     * because alternative frontends rarely mirror them.
     *
     * [sites] widens the source to more domains, written as [guessDomains] gives them, so a
     * built-in rule's swap covers its whole site (youtu.be, amazon.de) and not just [swap]'s
     * source, when that source is one of them. Their www./m./mobile. aliases count too; other
     * subdomains still don't.
     *
     * Returns the new URL, or null if the swap doesn't apply.
     */
    fun apply(url: String, swap: DomainSwap, sites: List<String> = emptyList()): String? {
        val from = normalizeDomain(swap.from) ?: return null
        val to = normalizeDomain(swap.to) ?: return null
        if (from == to) return null

        val schemeEnd = url.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = url.substring(0, schemeEnd).lowercase()
        if (scheme != "http" && scheme != "https") return null

        val authorityStart = schemeEnd + 3
        var authorityEnd = url.length
        for (i in authorityStart until url.length) {
            val c = url[i]
            if (c == '/' || c == '?' || c == '#') {
                authorityEnd = i
                break
            }
        }
        val authority = url.substring(authorityStart, authorityEnd)
        val hostStart = authority.lastIndexOf('@') + 1
        val portIdx = authority.indexOf(':', hostStart)
        val hostEnd = if (portIdx >= 0) portIdx else authority.length
        val host = authority.substring(hostStart, hostEnd).lowercase().trimEnd('.')

        if (host == to) return null
        // Only a swap from one of the sites covers them all: one typed for music.youtube.com
        // stays on music.youtube.com
        val widen = sites.any { isSite(from, it) }
        val isSite = isSite(host, from) || (widen && sites.any { isSite(host, it) })
        if (!isSite) return null

        val newAuthority = authority.substring(0, hostStart) + to + authority.substring(hostEnd)
        return url.substring(0, authorityStart) + newAuthority + url.substring(authorityEnd)
    }

    /** Applies the first swap in [swaps] that matches [url]; null if none does. */
    fun applyFirst(url: String, swaps: List<DomainSwap>, sites: List<String> = emptyList()): String? {
        for (swap in swaps) {
            apply(url, swap, sites)?.let { return it }
        }
        return null
    }

    /** Whether [host] is [site] or one of its aliases. A site "name.*" stands for name on any TLD. */
    private fun isSite(host: String, site: String): Boolean {
        val bare = aliasPrefixes.firstOrNull { host.startsWith(it) && host.length > it.length }
            ?.let { host.removePrefix(it) }
        if (site.endsWith(".*")) {
            val name = site.removeSuffix("*")
            return listOfNotNull(host, bare).any { it.startsWith(name) && anyTld.matches(it.removePrefix(name)) }
        }
        return host == site || bare == site
    }

    private val anyTld = Regex("^[a-z]{2,}(?:\\.[a-z]{2,})*$")

    private val literalDomain = Regex("([a-z0-9-]{2,}(?:\\.[a-z0-9-]+)*\\.[a-z]{2,})(?![a-z])", RegexOption.IGNORE_CASE)
    private val nameWithAnyTld = Regex("([a-z0-9-]{2,})\\(\\?:\\.\\[a-z]", RegexOption.IGNORE_CASE)

    /**
     * Every site a ClearURLs [urlPattern] names: its literal domains (`youtube.com`, `youtu.be`)
     * and names followed by a generic TLD group, as "name.*" (`amazon.*`). For [apply]'s sites.
     */
    fun guessDomains(urlPattern: String): List<String> {
        val unescaped = urlPattern.replace("\\/", "/").replace("\\.", ".")
        val literal = literalDomain.findAll(unescaped)
            .map { it.groupValues[1].lowercase() }
            .filter { !it.startsWith("a-z") }
            .mapNotNull { normalizeDomain(it) }
        val named = nameWithAnyTld.findAll(unescaped)
            .mapNotNull { normalizeDomain(it.groupValues[1].lowercase() + ".com")?.removeSuffix(".com") }
            .map { "$it.*" }
        return (literal + named).distinct().toList()
    }

    /**
     * Best-effort guess of a provider's main domain from its ClearURLs regex, used to prefill
     * the "from" field when patching a built-in rule. E.g.
     * `^https?:\/\/(?:[a-z0-9-]+\.)*?instagram(?:\.[a-z]{2,}){1,}` → `instagram.com`.
     */
    fun guessDomain(urlPattern: String, providerId: String): String? {
        val unescaped = urlPattern.replace("\\/", "/").replace("\\.", ".")
        // A literal domain such as "youtube.com" or "youtu.be"
        literalDomain.findAll(unescaped)
            .map { it.groupValues[1].lowercase() }
            .firstOrNull { candidate -> normalizeDomain(candidate) != null && !candidate.startsWith("a-z") }
            ?.let { return normalizeDomain(it) }
        // A name followed by a generic TLD group: "instagram(?:.[a-z]{2,})"
        nameWithAnyTld.find(unescaped)
            ?.let { return normalizeDomain(it.groupValues[1].lowercase() + ".com") }
        val id = providerId.lowercase().filter { it.isLetterOrDigit() || it == '-' }
        return if (id.isNotEmpty() && id != "globalrules") normalizeDomain("$id.com") else null
    }
}
