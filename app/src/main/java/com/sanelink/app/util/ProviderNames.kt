package com.sanelink.app.util

import java.util.concurrent.ConcurrentHashMap

private val formattedNameCache = ConcurrentHashMap<String, String>()

/** Turns a ClearURLs provider id ("amazon_search") into a display name ("Amazon Search"). */
fun formatProviderName(key: String): String {
    return formattedNameCache.getOrPut(key) {
        key.split("_", "-", " ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
    }
}

/**
 * The site a provider id stands for, used to pick its monogram or icon: "instagram" becomes
 * "instagram.com", "amazon search" becomes "amazon.com", "accounts.firefox.com" stays as is.
 */
fun providerMonogramKey(id: String): String {
    val base = id.lowercase()
        .substringBefore(' ')
        .substringBefore('_')
        .removePrefix("www.")
    return if ('.' in base) base else "$base.com"
}
