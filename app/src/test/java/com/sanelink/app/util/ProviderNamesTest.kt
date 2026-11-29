package com.sanelink.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderNamesTest {

    @Test
    fun plainIdGetsDotCom() {
        assertEquals("instagram.com", providerMonogramKey("instagram"))
    }

    @Test
    fun takesFirstWordOfMultiWordIds() {
        assertEquals("amazon.com", providerMonogramKey("amazon search"))
        assertEquals("amazon.com", providerMonogramKey("amazon_search"))
    }

    @Test
    fun domainIdsStayAsIs() {
        assertEquals("accounts.firefox.com", providerMonogramKey("accounts.firefox.com"))
        assertEquals("imdb.com", providerMonogramKey("imdb.com"))
    }

    @Test
    fun lowercasesAndDropsWww() {
        assertEquals("linkedin.com", providerMonogramKey("LinkedIn"))
        assertEquals("example.org", providerMonogramKey("www.example.org"))
    }
}
