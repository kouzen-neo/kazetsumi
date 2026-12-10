package com.kazetsumi.app.net

import com.kazetsumi.app.BuildConfig
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Shared HTTP clients; the DoH one is used while the DNS-over-HTTPS setting is on. */
class Http {
    private val plain: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain
                        .request()
                        .newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build(),
                )
            }.build()

    private val doh: OkHttpClient = plain.newBuilder().dns(DohDns(plain)).build()

    fun client(useDoh: Boolean): OkHttpClient = if (useDoh) doh else plain

    /**
     * For the in-app browser's DoH mode: keeps WebView's own User-Agent and leaves redirects
     * and cookies to [com.kazetsumi.app.browser.DohWebFetcher].
     */
    val browser: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .dns(DohDns(plain))
            .build()
    }

    companion object {
        private const val TIMEOUT_SECONDS = 30L

        /** Honest identification, as MangaDex asks of API clients. */
        val USER_AGENT = "Kazetsumi/${BuildConfig.VERSION_NAME}"
    }
}
