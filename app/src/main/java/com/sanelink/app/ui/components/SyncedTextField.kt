package com.sanelink.app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The longest text a link field takes: room for any link and the message around it, and small
 * enough to be saved with the screen (a much longer one crashes the app as it's left).
 */
internal const val MAX_LINK_INPUT = 10_000

/**
 * A text field's own value beside the plain text its screen holds, so the cursor stays put while
 * typing. The screen's text can lag a keystroke or two behind fast typing; only text this field
 * did not report itself (a paste button, clear) replaces what's in it.
 */
@Stable
internal class SyncedTextField(text: String) {
    var value by mutableStateOf(endOf(text))
        private set
    private var reported = text

    /** What was typed: kept, and passed to [report] when the text itself changed. */
    fun onValueChange(newValue: TextFieldValue, report: (String) -> Unit) {
        value = newValue
        if (newValue.text != reported) {
            reported = newValue.text
            report(newValue.text)
        }
    }

    fun sync(text: String) {
        if (text != reported) {
            reported = text
            value = endOf(text)
        }
    }

    private fun endOf(text: String) = TextFieldValue(text = text, selection = TextRange(text.length))
}

@Composable
internal fun rememberSyncedTextField(text: String): SyncedTextField {
    // Not keyed on the text: re-creating it on every keystroke moved the cursor to the end
    val field = remember { SyncedTextField(text) }
    // Not a LaunchedEffect: that starts a moment later, and a letter typed in between would be
    // taken back as if [text] had been set from outside
    DisposableEffect(text) {
        field.sync(text)
        onDispose { }
    }
    return field
}

/** Any touch on the field, or focus reaching it, brings the keyboard up, even if it was put away. */
@Composable
internal fun Modifier.showKeyboardOnTouch(): Modifier {
    val keyboardController = LocalSoftwareKeyboardController.current
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            keyboardController?.show()
        }
    }.onFocusChanged { if (it.isFocused) keyboardController?.show() }
}
