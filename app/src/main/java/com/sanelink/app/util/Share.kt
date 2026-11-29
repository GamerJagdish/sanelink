package com.sanelink.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.sanelink.app.ShareActivity

/** Shares [text] through the system sheet, leaving SaneLink itself out of the targets. */
fun shareLink(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val chooser = Intent.createChooser(send, null)
        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, ShareActivity::class.java)))
    context.startActivity(chooser)
}
