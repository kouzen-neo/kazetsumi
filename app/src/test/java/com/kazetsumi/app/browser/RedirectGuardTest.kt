package com.kazetsumi.app.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedirectGuardTest {
    @Test
    fun staysOnTheSameSite() {
        assertTrue(RedirectGuard.allows("www.mangakakalot.gg", "mangakakalot.gg", null))
        assertTrue(RedirectGuard.allows("img.weebcentral.com", "weebcentral.com", null))
    }

    @Test
    fun otherSitesNeedATappedLink() {
        assertFalse(RedirectGuard.allows("ad.track.xyz", "mangakakalot.gg", null))
        assertFalse(RedirectGuard.allows("ad.track.xyz", "mangakakalot.gg", "chapmanganato.to"))
        assertTrue(RedirectGuard.allows("chapmanganato.to", "mangakakalot.gg", "chapmanganato.to"))
    }

    @Test
    fun firstPageIsAlwaysAllowed() {
        assertTrue(RedirectGuard.allows("weebcentral.com", null, null))
    }
}
