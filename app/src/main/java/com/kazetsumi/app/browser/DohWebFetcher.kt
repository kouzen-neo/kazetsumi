package com.kazetsumi.app.browser

import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads the in-app browser's GET requests through the app's DNS-over-HTTPS client, so sites
 * an ISP blocks through DNS still open. WebView itself always uses the system resolver.
 *
 * Only hosts that already failed to load normally are rerouted ([reroute]); every other site
 * stays with WebView, so working sites (and sites reached through a VPN) are never touched.
 * Cloudflare often refuses this client, so a Cloudflare check on a page is handed back to
 * WebView, which then shows the error page with the remaining fixes.
 *
 * Limits: only GET goes through here (WebView gives no request body for POST, so forms and
 * logins load normally), and WebView cannot take a redirect response, so a redirected page is
 * moved with a short script instead.
 */
class DohWebFetcher(
    private val client: () -> OkHttpClient,
) {
    private val rerouted = ConcurrentHashMap.newKeySet<String>()

    fun isRerouted(host: String?): Boolean {
        val lower = host?.lowercase() ?: return false
        return rerouted.any { lower == it || lower.endsWith(".$it") }
    }

    /** Sends [host] through DoH from now on; false if it already was. */
    fun reroute(host: String): Boolean {
        val added = rerouted.add(host.lowercase())
        if (added) Log.i(TAG, "Rerouting $host through DNS-over-HTTPS")
        return added
    }

    /** Lets [host] load normally again (for a retry after turning on a VPN, for example). */
    fun forget(host: String) {
        rerouted.remove(host.lowercase())
    }

    /** The response for [request], or null to let WebView load it itself. */
    fun fetch(request: WebResourceRequest): WebResourceResponse? {
        if (request.method != "GET") return null
        val startUrl = request.url.toString().toHttpUrlOrNull() ?: return null
        val headers = forwardedHeaders(request.requestHeaders)
        val attempts = if (request.isForMainFrame) MAIN_FRAME_ATTEMPTS else 1
        var lastResponse: Response? = null
        return try {
            for (attempt in 1..attempts) {
                lastResponse?.close()
                lastResponse = null
                val result = fetchOnce(startUrl, headers, request.isForMainFrame)
                when (result) {
                    is FetchOutcome.Web -> return result.response
                    is FetchOutcome.None -> return null
                    is FetchOutcome.Raw -> {
                        if (result.response.code in TRANSIENT_SERVER_ERRORS && attempt < attempts) {
                            Log.i(TAG, "Retrying ${startUrl.host} after HTTP ${result.response.code}")
                            result.response.close()
                            Thread.sleep(RETRY_DELAY_MS)
                            continue
                        }
                        lastResponse = result.response
                        return toWebResponse(result.response)
                    }
                }
            }
            null
        } catch (e: IOException) {
            lastResponse?.close()
            Log.d(TAG, "DoH fetch failed for ${request.url.host}: ${e.message}")
            null
        } catch (_: InterruptedException) {
            lastResponse?.close()
            Thread.currentThread().interrupt()
            null
        }
    }

    private sealed interface FetchOutcome {
        data class Web(
            val response: WebResourceResponse,
        ) : FetchOutcome

        data class Raw(
            val response: Response,
        ) : FetchOutcome

        data object None : FetchOutcome
    }

    private fun fetchOnce(
        startUrl: okhttp3.HttpUrl,
        headers: Headers,
        isMainFrame: Boolean,
    ): FetchOutcome {
        var url = startUrl
        repeat(MAX_REDIRECTS) {
            val response =
                client()
                    .newCall(
                        Request
                            .Builder()
                            .url(url)
                            .headers(headers.withCookies(url.toString()))
                            .build(),
                    ).execute()
            storeCookies(url.toString(), response)
            val location = response.header("Location")?.let { url.resolve(it) }
            if (isMainFrame && response.header(CF_MITIGATED) == CF_CHALLENGE) {
                Log.i(TAG, "Cloudflare check on ${url.host}; DoH mode cannot pass it")
                response.close()
                return FetchOutcome.None
            }
            if (response.code !in REDIRECT_CODES) return FetchOutcome.Raw(response)
            response.close()
            if (location == null) return FetchOutcome.None
            if (isMainFrame) return FetchOutcome.Web(redirectPage(location.toString()))
            url = location
        }
        Log.w(TAG, "Too many redirects for ${startUrl.host}")
        return FetchOutcome.None
    }

    private fun Headers.withCookies(url: String): Headers {
        val cookies = CookieManager.getInstance().getCookie(url) ?: return this
        return newBuilder().set("Cookie", cookies).build()
    }

    private fun storeCookies(
        url: String,
        response: Response,
    ) {
        val manager = CookieManager.getInstance()
        response.headers("Set-Cookie").forEach { manager.setCookie(url, it) }
    }

    private fun toWebResponse(response: Response): WebResourceResponse? {
        val body = response.body ?: return null.also { response.close() }
        val type = body.contentType()
        val mime = type?.let { "${it.type}/${it.subtype}" } ?: DEFAULT_MIME
        val charset = type?.charset()?.name()
        val headers =
            response.headers
                .names()
                .filter { it.lowercase() !in DROPPED_RESPONSE_HEADERS }
                .associateWith { response.headers(it).joinToString(", ") }
        val reason = response.message.ifBlank { "HTTP ${response.code}" }
        return WebResourceResponse(mime, charset, response.code, reason, headers, body.byteStream())
    }

    private fun redirectPage(target: String): WebResourceResponse {
        val quoted = target.replace("\\", "\\\\").replace("'", "\\'")
        val html = "<!DOCTYPE html><script>location.replace('$quoted');</script>"
        return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(html.toByteArray()))
    }

    private fun forwardedHeaders(requestHeaders: Map<String, String>): Headers {
        val builder = Headers.Builder()
        requestHeaders
            .filterKeys { it.lowercase() !in DROPPED_REQUEST_HEADERS }
            .forEach { (name, value) -> builder.add(name, value) }
        return builder.build()
    }

    private companion object {
        const val TAG = "DohWebFetcher"
        const val MAX_REDIRECTS = 10
        const val MAIN_FRAME_ATTEMPTS = 2
        const val RETRY_DELAY_MS = 400L
        const val DEFAULT_MIME = "application/octet-stream"
        const val CF_MITIGATED = "cf-mitigated"
        const val CF_CHALLENGE = "challenge"

        /** WebResourceResponse refuses every 3xx status, so these never reach WebView. */
        val REDIRECT_CODES = 300..399

        /** Transient origin errors retried once on main-frame GET requests. */
        val TRANSIENT_SERVER_ERRORS = setOf(500, 502, 503, 504)

        /**
         * OkHttp handles compression and cookies itself; conditional headers are dropped so the
         * server never answers 304, which WebResourceResponse cannot carry.
         */
        val DROPPED_REQUEST_HEADERS = setOf("accept-encoding", "cookie", "if-none-match", "if-modified-since")

        /** The body is already decompressed, and cookies were stored above. */
        val DROPPED_RESPONSE_HEADERS = setOf("content-encoding", "content-length", "transfer-encoding", "set-cookie")
    }
}
