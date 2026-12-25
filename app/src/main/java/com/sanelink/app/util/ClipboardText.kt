package com.sanelink.app.util

import android.content.ClipboardManager
import android.content.Context

/** What the clipboard holds as text (a link copied as a URI included), or "" when it holds none. */
fun Context.clipboardText(): String =
    (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
        ?.primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
