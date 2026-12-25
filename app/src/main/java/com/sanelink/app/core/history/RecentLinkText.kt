package com.sanelink.app.core.history

/*
 * Pure text helpers for showing a recent link: where its trackers sit in the original URL,
 * which removed entries can't be pointed at, and short host / path labels.
 *
 * [RecentLink.removed] holds what the sanitizer reported: raw query keys exactly as they
 * appeared in the URL (case kept, not decoded, each name once), plus "redirect:<provider>"
 * for every redirect wrapper that was unwrapped. Keys removed after unwrapping belong to the
 * target URL, so they usually can't be found in the original's query.
 */

private const val REDIRECT_PREFIX = "redirect:"

private val QUERY_PAIR = Regex("[?&]([^&#=]+)(=[^&#]*)?")
private val HOST = Regex("^\\s*https?://(?:www\\.)?([^/?#\\s:]+)", RegexOption.IGNORE_CASE)
private val SCHEME_AND_HOST = Regex("^\\s*https?://(?:www\\.)?[^/?#\\s]*", RegexOption.IGNORE_CASE)

/** Whether a removed [entry] is an unwrapped redirect ("redirect:google") rather than a tracker. */
fun isRedirect(entry: String): Boolean = entry.startsWith(REDIRECT_PREFIX)

/** Trackers only: an unwrapped redirect isn't counted (it shows in a link's details). */
fun trackerCount(removed: List<String>): Int = removed.count { !isRedirect(it) }

/**
 * Character ranges in [original] of every removed `key=value` pair (without its `?`/`&`
 * separator), sorted by start. Only the query is searched, never the path or fragment.
 * Names match exactly; a name with no exact match falls back to a case-insensitive one.
 */
fun trackerRanges(original: String, removed: List<String>): List<IntRange> {
    // Like the sanitizer, a '?' inside the fragment doesn't start a query.
    val hash = original.indexOf('#')
    val queryEnd = if (hash >= 0) hash else original.length
    val queryStart = original.indexOf('?')
    if (queryStart < 0 || queryStart > queryEnd) return emptyList()

    val names = removed.filterNot(::isRedirect)
    if (names.isEmpty()) return emptyList()
    val pairs = QUERY_PAIR.findAll(original.substring(0, queryEnd), queryStart).toList()

    val ranges = mutableListOf<IntRange>()
    for (name in names.distinct()) {
        var hits = pairs.filter { it.groupValues[1] == name }
        if (hits.isEmpty()) hits = pairs.filter { it.groupValues[1].equals(name, ignoreCase = true) }
        hits.mapTo(ranges) { (it.range.first + 1)..it.range.last }
    }
    return ranges.distinct().sortedBy { it.first }
}

/**
 * Removed entries that [ranges] (from [trackerRanges]) can't point at in [original]: query
 * names with no range, in their original order, then the "redirect:" entries as they are.
 */
fun unplacedTrackers(removed: List<String>, ranges: List<IntRange>, original: String): List<String> {
    val placed = ranges.mapNotNull { range ->
        if (range.first < 0 || range.last >= original.length) null
        else original.substring(range).substringBefore('=')
    }
    val unplacedNames = removed.filterNot(::isRedirect).filter { name ->
        placed.none { it == name } && placed.none { it.equals(name, ignoreCase = true) }
    }
    return unplacedNames + removed.filter(::isRedirect)
}

/**
 * What a link before cleaning can't show struck in place, for the chips below it: the names of
 * [ranges] that start past [shownEnd] (where the text is cut off), then [unplacedTrackers].
 */
fun trackerChips(
    original: String,
    removed: List<String>,
    ranges: List<IntRange>,
    shownEnd: Int = original.length
): List<String> {
    val cutOff = ranges.filter { it.first >= shownEnd }.map { original.substring(it).substringBefore('=') }
    return (cutOff + unplacedTrackers(removed, ranges, original)).distinct()
}

/** Chip label for a "redirect:<provider>" entry, e.g. "redirect:google" -> "Unwrapped from Google". */
fun redirectChipLabel(entry: String): String =
    "Unwrapped from " + entry.removePrefix(REDIRECT_PREFIX).replaceFirstChar { it.titlecase() }

/**
 * The query parameter names of [url], in order, each once: the part after the first '?' and
 * before '#', split on '&', each name taken before its '='. Blank names are skipped.
 */
fun queryNames(url: String): List<String> {
    val query = url.substringBefore('#')
    val start = query.indexOf('?')
    if (start < 0) return emptyList()
    return query.substring(start + 1)
        .split('&')
        .map { it.substringBefore('=') }
        .filter { it.isNotBlank() }
        .distinct()
}

/** Lowercased host of an http(s) [url] without "www." or port, or null if it isn't one. Leading spaces are fine. */
fun linkHost(url: String): String? =
    HOST.find(url)?.groupValues?.get(1)?.lowercase()

/** Whether cleaning sent [original] to another site (unwrapped or swapped): then all of it went away. */
fun hostChanged(original: String, clean: String): Boolean {
    val before = linkHost(original)
    return before != null && before != linkHost(clean)
}

/**
 * [url] without scheme, "www." and host (port included), keeping path, query and fragment.
 * Null when nothing but "/" would be left, or [url] isn't an http(s) link.
 */
fun cleanPath(url: String): String? {
    val match = SCHEME_AND_HOST.find(url) ?: return null
    val rest = url.substring(match.range.last + 1)
    return rest.takeUnless { it.isEmpty() || it == "/" }
}
