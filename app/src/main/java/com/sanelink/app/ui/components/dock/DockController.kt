package com.sanelink.app.ui.components.dock

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.sanelink.app.R

/**
 * What the dock above the navigation bar shows: a short message about something that just
 * happened (with Undo when it can be taken back), or a link in the clipboard that still has
 * trackers. One at a time; a new one replaces the one showing.
 */
sealed interface DockMessage {
    /** Distinguishes two messages with the same text, so a repeat still restarts its timer. */
    val key: Long

    /** How long it stays before leaving by itself, or null to stay until acted on. */
    val durationMillis: Long?

    /** Something done, or worth knowing: "Clean link copied", "Clipboard is empty". */
    data class Note(
        val text: String,
        @DrawableRes val icon: Int = R.drawable.ic_check,
        override val key: Long = nextKey()
    ) : DockMessage {
        override val durationMillis: Long get() = NOTE_MILLIS
    }

    /**
     * Things that can be taken back, collected while they keep coming: delete three rules in a
     * row and it reads "3 rules deleted". Each Undo takes back the newest one (an undo stack),
     * so three taps bring all three back.
     */
    data class Undoable(
        /** Actions of the same kind collect into one message; another kind starts afresh. */
        val kind: String,
        /** What the message says for this many actions: "Rule deleted", "3 rules deleted". */
        val describe: (Int) -> String,
        @DrawableRes val icon: Int,
        /** One per action, newest last. */
        val undos: List<() -> Unit>,
        val actionLabel: String = "Undo",
        @DrawableRes val actionIcon: Int = R.drawable.ic_undo,
        override val key: Long = nextKey()
    ) : DockMessage {
        val text: String get() = describe(undos.size)
        override val durationMillis: Long get() = UNDO_MILLIS
    }

    /** A link in the clipboard that cleaning would change: Clean it, or dismiss. */
    data class ClipboardLink(
        val host: String,
        val trackers: Int,
        val original: String,
        val cleaned: String,
        /** When it was copied, which tells this copy from a later one of the same link. */
        val stamp: Long,
        override val key: Long = nextKey()
    ) : DockMessage {
        override val durationMillis: Long? get() = null
    }

    companion object {
        /** Notes have nothing to act on: long enough to read, then out of the way. */
        const val NOTE_MILLIS = 2_000L
        const val UNDO_MILLIS = 6_000L
        private var counter = 0L
        internal fun nextKey(): Long = ++counter
    }
}

/**
 * The dock's state, owned by the main screen. Screens post messages through [LocalDock].
 * Messages only show over the main screens: the bar (and so the dock) is hidden under a page.
 */
@Stable
class DockController {
    var current by mutableStateOf<DockMessage?>(null)
        private set

    fun show(message: DockMessage) {
        current = message
    }

    /**
     * Offers Undo for an action. With [collect] (actions on separate things, like deleting
     * rules), while the message for the same [kind] is still showing the action joins it (the
     * count goes up and its time starts again). Without it (a switch, which has one state to go
     * back to) it replaces that message. Any other message showing is replaced, and anything
     * that could have been undone there stays done.
     */
    fun offerUndo(
        kind: String,
        @DrawableRes icon: Int,
        describe: (Int) -> String,
        collect: Boolean = true,
        undo: () -> Unit
    ) {
        val showing = current
        current = if (collect && showing is DockMessage.Undoable && showing.kind == kind) {
            // No cap: each entry is one small closure, and the stack is let go 6s after the last action
            showing.copy(undos = showing.undos + undo, key = DockMessage.nextKey())
        } else {
            DockMessage.Undoable(kind, describe, icon, listOf(undo))
        }
    }

    /** Takes down the Undo for [kind], if showing: what it would undo has been undone another way. */
    fun withdrawUndo(kind: String) {
        val showing = current
        if (showing is DockMessage.Undoable && showing.kind == kind) current = null
    }

    /** Takes back the newest action of [message]; the message stays for the rest, if any. */
    fun undo(message: DockMessage.Undoable) {
        if (current?.key != message.key) return
        message.undos.lastOrNull()?.invoke()
        val rest = message.undos.dropLast(1)
        current = if (rest.isEmpty()) null else message.copy(undos = rest, key = DockMessage.nextKey())
    }

    /** Takes [message] down, if it is still the one showing. */
    fun dismiss(message: DockMessage) {
        if (current?.key == message.key) current = null
    }

    fun dismissAll() {
        current = null
    }
}

val LocalDock = staticCompositionLocalOf<DockController?> { null }

/** Set while the dock is leaving, so its content plays its exit before the card goes. */
@Stable
class DockLeaving {
    var value by mutableStateOf(false)
}

val LocalDockLeaving = staticCompositionLocalOf { DockLeaving() }
