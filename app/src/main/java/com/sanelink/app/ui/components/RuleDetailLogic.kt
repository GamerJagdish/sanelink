package com.sanelink.app.ui.components

import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.sanitizer.UrlSanitizer
import com.sanelink.app.core.sanitizer.compileParamRule

/** A recent link the open rule covers, and the URL in it the rule applies to. */
data class CoveredLink(val link: RecentLink, val url: String)

private const val ShortPathMax = 18

/**
 * A covered link's pill label: the leading path segments that fit in 18 characters, with "…"
 * when more follows ("/p/Cxyz123/" → "/p/Cxyz123", "/r/technology/comments/xyz" →
 * "/r/technology/…"). Null for a link with no path, which is labelled by its time instead.
 */
internal fun shortPath(url: String): String? {
    val rest = url.substringAfter("://", "")
    val cut = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
    if (cut < 0) return null
    val path = rest.substring(cut).substringBefore('?').substringBefore('#')
    val segments = path.split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty()) return null
    val parts = mutableListOf<String>()
    for ((i, segment) in segments.withIndex()) {
        val candidate = "/" + (parts + segment).joinToString("/")
        val tail = if (i < segments.lastIndex) 2 else 0
        if (candidate.length + tail > ShortPathMax) break
        parts += segment
    }
    if (parts.isEmpty()) return ("/" + segments.first()).take(ShortPathMax - 1) + "…"
    val shown = "/" + parts.joinToString("/")
    return if (parts.size < segments.size) "$shown/…" else shown
}

/** What adding a typed tracker does to the rule being edited. */
sealed interface AddDecision {
    /** Nothing typed. */
    data object Ignore : AddDecision

    /** Not a parameter name or pattern that can be compiled. */
    data object Invalid : AddDecision

    /** Already stripped (built in and not kept, or added before): [name] is the existing chip. */
    data class AlreadyStripped(val name: String) : AddDecision

    /** A built-in tracker you kept: strip it again (no second chip). [name] is the kept entry. */
    data class Unkeep(val name: String) : AddDecision

    /** A new tracker to strip. */
    data class Add(val name: String) : AddDecision
}

/** Feedback under the add field. */
sealed interface AddFeedback {
    data object None : AddFeedback
    data object AlreadyStripped : AddFeedback
    data object Invalid : AddFeedback
}

/** "?ref_id=abc" → "ref_id": the name a person most likely meant. */
internal fun normalizeTrackerInput(input: String): String {
    var name = input.trim().substringBefore('=')
    if (name.firstOrNull() in setOf('?', '&', '#')) name = name.drop(1)
    return name.trim()
}

/**
 * Decides what typing [input] into the add field does, given the rule's built-in trackers
 * [base], the ones you keep ([removed]) and the ones you added ([added]). Names compare
 * ignoring case.
 */
internal fun decideAdd(input: String, base: List<String>, removed: List<String>, added: List<String>): AddDecision {
    val name = normalizeTrackerInput(input)
    if (name.isEmpty()) return AddDecision.Ignore
    if (name.any { it.isWhitespace() } || compileParamRule(name) == null) return AddDecision.Invalid
    removed.firstOrNull { kept -> kept.equals(name, ignoreCase = true) && base.any { it.equals(kept, ignoreCase = true) } }
        ?.let { return AddDecision.Unkeep(it) }
    base.firstOrNull { it.equals(name, ignoreCase = true) }?.let { return AddDecision.AlreadyStripped(it) }
    added.firstOrNull { it.equals(name, ignoreCase = true) }?.let { return AddDecision.AlreadyStripped(it) }
    return AddDecision.Add(name)
}

/**
 * The trackers you added and the ones you keep ([added] to [removed]) once this decision is
 * carried out: what + does, and what Save does for a name still in the field.
 */
internal fun AddDecision.applied(added: List<String>, removed: List<String>): Pair<List<String>, List<String>> = when (this) {
    is AddDecision.Add -> (added + name) to removed
    is AddDecision.Unkeep -> added to (removed - name)
    else -> added to removed
}

/**
 * The link Paste puts in Try it, from the clipboard's [text]: the first URL in it the rule
 * [covers], else its first URL, else the trimmed text. Share text such as "Look at this
 * https://…" then tries the link, not the whole sentence.
 */
internal fun pastedSample(text: String, covers: (String) -> Boolean): String {
    val urls = UrlSanitizer.urlsIn(text)
    return urls.firstOrNull(covers) ?: urls.firstOrNull() ?: text.trim()
}

/**
 * The added-tracker chips to show: every one in [added], plus the [leaving] ones (name to the
 * position it had) still animating out, back in their old places. Display only; a leaving chip
 * is already gone from the rule.
 */
internal fun chipsWithLeaving(added: List<String>, leaving: Map<String, Int>): List<String> {
    if (leaving.isEmpty()) return added
    val shown = added.toMutableList()
    leaving.entries
        .filter { (name, _) -> name !in added }
        .sortedBy { it.value }
        .forEach { (name, at) -> shown.add(at.coerceIn(0, shown.size), name) }
    return shown
}

/** The tracker names in a custom rule's tracker field: "a=1, ?b&c" → a, b, c. */
internal fun trackerNames(text: String): List<String> =
    text.split(',', ' ', '&', '\n')
        .map { it.substringBefore('=').trim().trimStart('?') }
        .filter { it.isNotEmpty() }

/** [params] plus the trackers still typed in the field ([typed]), each name once ignoring case. */
internal fun withTypedTrackers(params: List<String>, typed: String): List<String> =
    trackerNames(typed).fold(params) { all, name ->
        if (all.any { it.equals(name, ignoreCase = true) }) all else all + name
    }
