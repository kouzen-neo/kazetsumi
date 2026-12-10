package com.kazetsumi.app.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterRulesTest {
    private fun rules(vararg lines: String) = FilterRules.Builder().addLines(lines.asSequence()).build()

    @Test
    fun hostRulesCoverSubdomains() {
        val rules = rules("||ads.example.com^", "||tracker.net^\$third-party,script")
        assertTrue(rules.isBlockedHost("ads.example.com"))
        assertTrue(rules.isBlockedHost("cdn.ads.example.com"))
        assertTrue(rules.isBlockedHost("x.tracker.net"))
        assertFalse(rules.isBlockedHost("example.com"))
        assertFalse(rules.isBlockedHost("notads.example.com"))
    }

    @Test
    fun skipsRulesLimitedToSitesOrRewriting() {
        val rules = rules("||cdn.example.org^\$domain=manga.site", "||api.example.org^\$removeparam=utm", "/banner/*", "! comment")
        assertFalse(rules.isBlockedHost("cdn.example.org"))
        assertFalse(rules.isBlockedHost("api.example.org"))
        assertEquals(0, rules.hostRuleCount)
    }

    @Test
    fun exceptionsWin() {
        val rules = rules("||example.net^", "@@||static.example.net^")
        assertTrue(rules.isBlockedHost("ads.example.net"))
        assertFalse(rules.isBlockedHost("static.example.net"))
    }

    @Test
    fun hidingRulesPerSiteAndGeneric() {
        val rules =
            rules(
                "##.ad-banner",
                "manga.site,other.site##div[id^=\"pop\"]",
                "~skip.site##.wide",
                "manga.site##.x:has-text(Ad)",
                "manga.site#@#.ad-banner",
            )
        assertEquals(".ad-banner{display:none!important}", rules.hidingCss("example.com"))
        assertEquals(
            ".ad-banner{display:none!important}\ndiv[id^=\"pop\"]{display:none!important}",
            rules.hidingCss("www.manga.site"),
        )
        assertEquals(3, rules.hidingRuleCount)
    }
}
