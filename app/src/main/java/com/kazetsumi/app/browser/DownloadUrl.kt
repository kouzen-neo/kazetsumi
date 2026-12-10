package com.kazetsumi.app.browser

import java.net.URI
import java.net.URISyntaxException

/**
 * Addresses to try with gallery-dl for a page the browser shows. Many sites send phones to a
 * mobile host ("m.webtoons.com") that gallery-dl does not know, while the same path on the
 * desktop host works; the page's own address is tried first.
 */
object DownloadUrl {
    private const val MOBILE_PREFIX = "m."
    private const val DESKTOP_PREFIX = "www."

    fun candidates(pageUrl: String): List<String> {
        val uri =
            try {
                URI(pageUrl)
            } catch (e: URISyntaxException) {
                return listOf(pageUrl)
            }
        val host = uri.host ?: return listOf(pageUrl)
        if (!host.startsWith(MOBILE_PREFIX)) return listOf(pageUrl)
        val desktop = DESKTOP_PREFIX + host.removePrefix(MOBILE_PREFIX)
        val start = pageUrl.indexOf(host)
        return listOf(pageUrl, pageUrl.substring(0, start) + desktop + pageUrl.substring(start + host.length))
    }
}
