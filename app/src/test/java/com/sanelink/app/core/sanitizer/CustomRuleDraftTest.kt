package com.sanelink.app.core.sanitizer

import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.ProviderRule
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

    /** The rule the editor saves with these fields. */
    private fun CustomRuleFields.save(): CustomRule? = CustomRuleDraft.build(
        simple = simple, id = "id3", name = currentName, domain = site, target = target, params = params,
        keepBuiltIn = keepBuiltIn, urlPattern = urlPattern, rewritePattern = rewritePattern,
        rewriteReplacement = rewriteReplacement, isEnabled = true, forPreview = false
    )

    private val swapFields = CustomRuleFields.of(simple(target = "rxddit.com"))

    private val links = listOf(
        "https://www.reddit.com/r/Android/comments/12345/post/?utm_source=share&share_id=abc&rdt=456&id=7#c1",
        "https://reddit.com",
        "https://reddit.com?share_id=1",
        "http://m.reddit.com/r/all",
        "HTTPS://Mobile.Reddit.com:443/r/all",
        "https://user:pw@www.reddit.com/r/all",
        // Another subdomain isn't mirrored, and these are other sites
        "https://old.reddit.com/r/all?share_id=1",
        "https://reddit.com.evil.org/r/all",
        "https://notreddit.com/r/all",
        "https://example.org/?u=https://www.reddit.com/r/all"
    )

    private val builtIn = ClearUrlsData(
        mapOf(
            "globalRules" to ProviderRule(urlPattern = ".*", rules = listOf("utm_source")),
            "reddit" to ProviderRule(urlPattern = "^https?://(?:[a-z0-9-]+\\.)*?reddit.com", rules = listOf("rdt"))
        )
    )

    private fun clean(rule: CustomRule?, link: String) =
        UrlSanitizer(builtIn, listOf(rule!!)).sanitizeSingleUrl(link)

    @Test
    fun `a site swap cleans the same in either form`() {
        for (keep in listOf(true, false)) {
            val fields = swapFields.copy(keepBuiltIn = keep)
            for (link in links) {
                assertEquals("$link, built-in $keep", clean(fields.save(), link), clean(fields.toRegex().save(), link))
            }
        }
        // Built-in cleaning still sees Reddit before the link moves to the other site
        assertEquals(
            "https://rxddit.com/r/Android/comments/12345/post/?id=7#c1",
            clean(swapFields.toRegex().save(), links[0]).cleanText
        )
    }

    @Test
    fun `the swap shown as find and replace does what the swap does`() {
        for (target in listOf("rxddit.com", "9gag.com")) {
            val shown = swapFields.copy(swapTo = target).toRegex()
            assertNull(CustomRuleValidator.rewriteError(shown.rewritePattern, shown.rewriteReplacement))
            for (link in links) {
                assertEquals(
                    link,
                    DomainSwapper.apply(link, DomainSwap("reddit.com", target)) ?: link,
                    Regex(shown.rewritePattern, RegexOption.IGNORE_CASE).replace(link, shown.rewriteReplacement)
                )
            }
        }
    }

    @Test
    fun `switching forms and back changes nothing`() {
        val rules = listOf(
            simple(), simple(target = "rxddit.com"), regex(),
            regex(find = "^https://a\\.com/(.*)", replace = "https://b.com/$1"),
            regex(pattern = DomainSwapper.urlPatternFor("reddit.com"))
        )
        for (rule in rules) {
            val opened = CustomRuleFields.of(rule)
            val back = if (opened.simple) opened.toRegex().toSimple() else opened.toSimple().toRegex()
            assertEquals(opened, back)
        }
    }

    @Test
    fun `a swap on a pattern of your own opens again as saved`() {
        val fields = swapFields.toRegex().copy(name = "Subreddits", urlPattern = "^https?://(?:www\\.)?reddit\\.com/r/")
        val saved = fields.save()!!
        assertEquals("rxddit.com", saved.swapToDomain)
        assertEquals(fields, CustomRuleFields.of(saved))
        assertEquals("rxddit.com", CustomRuleFields.of(saved).toSimple().swapTo)
    }

    @Test
    fun `going back to simple follows what you did to the swap`() {
        val shown = swapFields.toRegex()
        assertEquals("fixupx.com", shown.copy(rewriteReplacement = "$1fixupx.com").toSimple().swapTo)
        assertEquals("", shown.copy(rewritePattern = "", rewriteReplacement = "").toSimple().swapTo)
        // A rewrite of your own is saved as one, and waits in the regex form
        val own = shown.copy(rewriteReplacement = "$1rxddit.com/new")
        assertEquals("$1rxddit.com/new", own.save()!!.rewriteReplacement)
        assertNull(own.save()!!.swapToDomain)
        assertEquals(own.rewriteReplacement, own.toSimple().toRegex().rewriteReplacement)
    }

    @Test
    fun `a site typed to open on survives a look at a rewrite of your own`() {
        val typed = CustomRuleFields.of(null).copy(
            website = "reddit.com", swapTo = "rxddit.com", rewritePattern = "foo", rewriteReplacement = "bar"
        )
        assertEquals("rxddit.com", typed.toRegex().toSimple().swapTo)
        assertEquals("foo", typed.toRegex().rewritePattern)
    }

    @Test
    fun `the pattern follows a site changed since the last switch`() {
        val moved = swapFields.toRegex().toSimple().copy(website = "x.com", swapTo = "")
        assertEquals(DomainSwapper.urlPatternFor("x.com"), moved.toRegex().urlPattern)
        assertEquals("", moved.toRegex().rewritePattern)
        // Half a site typed: nothing to write out, nothing lost
        val half = CustomRuleFields.of(null).copy(website = "reddit", swapTo = "rxd")
        assertEquals(half, half.toRegex().toSimple())
    }

    @Test
    fun `an automatic name follows the site`() {
        val opened = CustomRuleFields.of(simple(target = "rxddit.com"))
        assertEquals("x.com → fixupx.com", opened.copy(website = "x.com", swapTo = "fixupx.com").save()!!.name)
        assertEquals("reddit.com", opened.copy(swapTo = "").save()!!.name)
        // Filled in for the regex form, which needs one, and automatic again after it
        val regex = opened.toRegex()
        assertEquals("reddit.com → rxddit.com", regex.name)
        assertEquals("x.com", regex.toSimple().copy(website = "x.com", swapTo = "").save()!!.name)
        val moved = regex.copy(rewriteReplacement = "$1fixupx.com").toSimple()
        assertEquals("reddit.com → fixupx.com", moved.save()!!.name)
    }

    @Test
    fun `an automatic name follows the regex form too`() {
        val regex = CustomRuleFields.of(simple(target = "rxddit.com")).toRegex()
        assertEquals("reddit.com → rxddit.com", regex.currentName)
        assertEquals("reddit.com → fixupx.com", regex.copy(rewriteReplacement = "$1fixupx.com").currentName)
        assertEquals("reddit.com", regex.copy(rewritePattern = "", rewriteReplacement = "").currentName)
        // A rewrite of your own goes wherever it goes: the name only says which site it's for
        assertEquals("reddit.com", regex.copy(rewriteReplacement = "$1rxddit.com/new").currentName)
        assertEquals("Mine", regex.copy(name = "Mine", rewriteReplacement = "$1fixupx.com").currentName)
        assertEquals("", regex.copy(name = "").currentName)
        // Typing on after it, space first
        assertEquals("reddit.com → rxddit.com ", regex.copy(name = regex.name + " ").currentName)
    }

    @Test
    fun `a typed name never changes`() {
        val opened = CustomRuleFields.of(simple(name = "Reddit", target = "rxddit.com"))
        val changed = opened.toRegex().toSimple().copy(website = "x.com", swapTo = "")
        assertEquals("Reddit", changed.save()!!.name)
        assertEquals("Reddit", changed.toRegex().save()!!.name)
    }

    @Test
    fun `only a pattern or rewrite of your own is lost to a simple rule or a patch`() {
        val filledIn = swapFields.toRegex()
        assertEquals(false, filledIn.hasOwnRegex)
        assertEquals(false, CustomRuleFields.of(null).toRegex().hasOwnRegex)
        assertEquals(true, filledIn.copy(urlPattern = "^https?://(?:www\\.)?reddit\\.com").hasOwnRegex)
        assertEquals(true, filledIn.copy(rewriteReplacement = "$1rxddit.com/new").hasOwnRegex)
        // It's still there, unseen, behind the simple form
        assertEquals(true, filledIn.copy(urlPattern = "reddit").toSimple().hasOwnRegex)
        assertEquals(false, swapFields.hasOwnRegex)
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
