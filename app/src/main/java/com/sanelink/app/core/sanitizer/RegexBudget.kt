package com.sanelink.app.core.sanitizer

/** Thrown out of a guarded regex run when its [RegexBudget] ran out ([timedOut]) or was called off. */
class RegexStoppedException(val timedOut: Boolean) :
    RuntimeException(if (timedOut) "Pattern took too long" else "Pattern run was called off")

/**
 * A time limit for regexes typed by the user, which can backtrack for seconds or forever. A
 * regex reads its input through [guard], and every so often the budget checks the clock and
 * [isActive]: past either, the match stops by throwing [RegexStoppedException].
 *
 * One budget belongs to one run on one thread.
 */
class RegexBudget(
    timeoutMillis: Long,
    private val isActive: () -> Boolean = { true },
    private val nanoTime: () -> Long = System::nanoTime
) {
    private val deadline = nanoTime() + timeoutMillis * 1_000_000
    private var reads = 0

    /** Stops the run now if it's over time or called off. */
    fun check() {
        if (!isActive()) throw RegexStoppedException(timedOut = false)
        if (nanoTime() - deadline > 0) throw RegexStoppedException(timedOut = true)
    }

    /** [text] for a regex to read: each read counts, and every [CHECK_EVERY] reads checks the budget. */
    fun guard(text: CharSequence): CharSequence = GuardedText(text, this)

    internal fun onRead() {
        if (++reads and (CHECK_EVERY - 1) == 0) check()
    }

    private class GuardedText(private val text: CharSequence, private val budget: RegexBudget) : CharSequence {
        override val length: Int get() = text.length
        override fun get(index: Int): Char {
            budget.onRead()
            return text[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            GuardedText(text.subSequence(startIndex, endIndex), budget)
        override fun toString(): String = text.toString()
    }

    private companion object {
        /** A power of two, so the count is a mask. */
        const val CHECK_EVERY = 1024
    }
}
