package com.sanelink.app.util

/** "1 tracker", "3 trackers". */
fun trackersLabel(count: Int): String = if (count == 1) "1 tracker" else "$count trackers"

/** " (Removed 3 trackers)", to end a message about a cleaned link; "" when it had no trackers. */
fun removedNote(count: Int): String = if (count > 0) " (Removed ${trackersLabel(count)})" else ""

/** What auto-clean says after cleaning a copied link. */
fun autoCleanedMessage(count: Int): String =
    if (count > 0) "SaneLink: removed ${trackersLabel(count)}" else "SaneLink: clean link copied"
