package com.sanelink.app.core.sanitizer

/**
 * The built-in rules' switches: which rules are off, and, after the master switch turned the
 * rest off as well, which ones were off before that ([beforeAllOff]), so it can bring back
 * exactly that setup: off and on again is a pause that changes nothing.
 *
 * The memory ends when it has nothing left to bring back: the master used it, or the rules it
 * would switch on are all on again.
 */
data class BuiltInSwitches(val disabled: Set<String>, val beforeAllOff: Set<String>? = null) {

    /** The master switch off. Unchanged when every rule in [all] is off already. */
    fun allOff(all: Set<String>): BuiltInSwitches =
        if (all.all { it in disabled }) this
        else BuiltInSwitches(disabled = all, beforeAllOff = disabled)

    /** The master switch on: back to the memory, or every rule on. Unchanged when any rule in [all] is on. */
    fun allOn(all: Set<String>): BuiltInSwitches =
        if (all.isEmpty() || all.any { it !in disabled }) this
        else BuiltInSwitches(disabled = beforeAllOff.orEmpty() intersect all)

    /** One rule's own switch. */
    fun withRule(id: String, enabled: Boolean): BuiltInSwitches {
        val now = if (enabled) disabled - id else disabled + id
        return BuiltInSwitches(now, beforeAllOff?.takeUnless { it.containsAll(now) })
    }
}
