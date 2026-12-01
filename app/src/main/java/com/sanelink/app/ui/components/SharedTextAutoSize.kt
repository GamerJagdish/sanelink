package com.sanelink.app.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Step-based auto size shared by texts that should match, such as two tiles' titles side by
 * side: each finds the largest size it fits at on its own, and all of them use the smallest of
 * those. So when one has to shrink, the others shrink with it, and they grow back together.
 */
@Stable
class SharedTextAutoSize(private val min: TextUnit, private val max: TextUnit, private val step: TextUnit = 1.sp) {

    /** Each member's own fit, in sp. Read while measuring, so a change re-measures the others. */
    private val fits = mutableStateMapOf<Any, Float>()

    /** The auto size for the text known as [key]. */
    fun member(key: Any): TextAutoSize = Member(key)

    private inner class Member(val key: Any) : TextAutoSize {
        private val owner get() = this@SharedTextAutoSize

        override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
            var size = max.value
            while (size > min.value) {
                val layout = performLayout(constraints, text, size.sp)
                if (!layout.didOverflowWidth && !layout.didOverflowHeight) break
                size -= step.value
            }
            size = size.coerceAtLeast(min.value)
            if (fits[key] != size) fits[key] = size
            return (fits.values.minOrNull() ?: size).sp
        }

        override fun equals(other: Any?): Boolean = other is Member && other.owner === owner && other.key == key

        override fun hashCode(): Int = 31 * System.identityHashCode(owner) + key.hashCode()
    }
}

/** A [SharedTextAutoSize] kept for the life of the caller; a new one when the bounds change. */
@Composable
fun rememberSharedTextAutoSize(min: TextUnit, max: TextUnit): SharedTextAutoSize =
    remember(min, max) { SharedTextAutoSize(min, max) }
