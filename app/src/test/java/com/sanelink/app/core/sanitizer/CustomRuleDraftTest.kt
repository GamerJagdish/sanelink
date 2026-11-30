package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.CustomRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CustomRuleDraftTest {

    private fun simple(
        name: String = "",
        domain: String? = "reddit.com",
        target: String? = null,
        params: List<String> = listOf("share_id"),
        keepBuiltIn: Boolean = true,
        isEnabled: Boolean = true,
        forPreview: Boolean = false
    ) = CustomRuleDraft.build(
        simple = true, id = "id1", name = name, domain = domain, target = target, params = params,
        keepBuiltIn = keepBuiltIn, urlPattern = "", rewritePattern = "", rewriteReplacement = "",
        isEnabled = isEnabled, forPreview = forPreview
    )

    private fun regex(
        name: String = "Reddit to Redlib",
        pattern: String = "^https?://(?:www\\.)?reddit\\.com",
        find: String = "",
        replace: String = "",
        forPreview: Boolean = false
    ) = CustomRuleDraft.build(
        simple = false, id = "id2", name = name, domain = null, target = null, params = listOf("rdt"),
        keepBuiltIn = false, urlPattern = pattern, rewritePattern = find, rewriteReplacement = replace,
        isEnabled = false, forPreview = forPreview
    )

    @Test
    fun `simple rule with a swap is built as before`() {
        val expected = CustomRule(
            id = "id1",
            name = "reddit.com → redlib.catsarch.com",
            urlPattern = DomainSwapper.urlPatternFor("reddit.com"),
            stripParameters = listOf("share_id"),
            matchDomain = "reddit.com",
            swapToDomain = "redlib.catsarch.com",
            keepBuiltInCleaning = true,
            isEnabled = true
        )
        assertEquals(expected, simple(target = "redlib.catsarch.com"))
    }

    @Test
    fun `simple rule without a swap falls back to its domain as name`() {
        val rule = simple(isEnabled = false)!!
        assertEquals("reddit.com", rule.name)
        assertNull(rule.swapToDomain)
        assertEquals(false, rule.isEnabled)
    }

    @Test
    fun `a typed name is trimmed and kept`() {
        assertEquals("My rule", simple(name = "  My rule ")!!.name)
    }

    @Test
    fun `simple rule needs a domain`() {
        assertNull(simple(domain = null))
        assertNull(simple(domain = null, forPreview = true))
    }

    @Test
    fun `regex rule with a rewrite is built as before`() {
        val expected = CustomRule(
            id = "id2",
            name = "Reddit to Redlib",
            urlPattern = "^https?://(?:www\\.)?reddit\\.com",
            stripParameters = listOf("rdt"),
            rewritePattern = "^https?://(?:www\\.)?reddit\\.com/(.*)",
            rewriteReplacement = "https://redlib.catsarch.com/$1",
            keepBuiltInCleaning = false,
            isEnabled = false
        )
        assertEquals(
            expected,
            regex(find = " ^https?://(?:www\\.)?reddit\\.com/(.*) ", replace = "https://redlib.catsarch.com/$1 ")
        )
    }

    @Test
    fun `regex rule without a rewrite has none`() {
        val rule = regex()!!
        assertNull(rule.rewritePattern)
        assertNull(rule.rewriteReplacement)
    }

    @Test
    fun `saving a regex rule needs a name, a valid pattern and a valid rewrite`() {
        assertNull(regex(name = " "))
        assertNull(regex(pattern = ""))
        assertNull(regex(pattern = "^https?://(reddit"))
        assertNull(regex(find = "^https://a\\.com/(.*)", replace = ""))
    }

    @Test
    fun `the preview allows a blank name and drops a broken rewrite`() {
        val rule = regex(name = "", find = "^https://a\\.com/(.*)", replace = "", forPreview = true)
        assertNotNull(rule)
        assertEquals("", rule!!.name)
        assertNull(rule.rewritePattern)
        assertNull(rule.rewriteReplacement)
        assertNull(regex(pattern = "^https?://(reddit", forPreview = true))
    }

    @Test
    fun `the preview allows a rule that changes nothing`() {
        assertNotNull(simple(params = emptyList(), forPreview = true))
    }

    @Test
    fun `fields of a rule match what the editor opens with`() {
        assertEquals(
            CustomRuleFields(true, "", "", "", emptyList(), true, "", "", ""),
            CustomRuleFields.of(null)
        )
        val rule = regex(find = "^https://a\\.com/(.*)", replace = "https://b.com/$1")!!
        val fields = CustomRuleFields.of(rule)
        assertEquals(false, fields.simple)
        assertEquals(false, fields.keepBuiltIn)
        assertEquals(rule.urlPattern, fields.urlPattern)
        assertEquals("https://b.com/$1", fields.rewriteReplacement)
        assertEquals(true, CustomRuleFields.of(simple()!!).simple)
    }
}
