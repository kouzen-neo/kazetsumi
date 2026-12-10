package com.kazetsumi.app.browser

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Ad blocking for the in-app browser: the AdGuard filter lists from [AdFilters] plus a short
 * built-in list of ad networks common on manga sites, which works before the lists download.
 */
object AdBlocker {
    val BUILT_IN_HOSTS =
        setOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "google-analytics.com",
            "googletagmanager.com",
            "adservice.google.com",
            "amazon-adsystem.com",
            "adnxs.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "adsterra.com",
            "exoclick.com",
            "juicyads.com",
            "trafficjunky.net",
            "onclickads.net",
            "onclkds.com",
            "hilltopads.net",
            "a-ads.com",
            "mgid.com",
            "taboola.com",
            "outbrain.com",
            "criteo.com",
            "adskeeper.com",
            "clickadu.com",
            "pushame.com",
            "richpush.co",
            "monetag.com",
            "highperformanceformat.com",
            "profitablecpmrate.com",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "mc.yandex.ru",
        )

    fun emptyResponse() = WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
}
