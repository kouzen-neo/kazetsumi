package com.kazetsumi.app.browser

import android.content.Context
import android.webkit.CookieManager
import androidx.core.net.toUri
import java.io.File

/**
 * Hands the in-app browser's cookies (logins, Cloudflare clearance) to gallery-dl
 * as a Netscape cookies.txt file. Cookies are collected per host and merged.
 */
class CookieExport(
    context: Context,
) {
    private val target = File(context.filesDir, FILE_NAME)
    private val byHost = mutableMapOf<String, String>()

    fun file(): File? = target.takeIf { it.exists() }

    @Synchronized
    fun capture(url: String) {
        val host = url.toUri().host ?: return
        val cookies = CookieManager.getInstance().getCookie(url) ?: return
        if (byHost[host] == cookies) return
        byHost[host] = cookies
        write()
    }

    @Synchronized
    fun clear() {
        byHost.clear()
        target.delete()
        CookieManager.getInstance().removeAllCookies(null)
    }

    private fun write() {
        val lines =
            buildList {
                add(HEADER)
                for ((host, cookies) in byHost) {
                    for (pair in cookies.split(';')) {
                        val name = pair.substringBefore('=').trim()
                        if (name.isEmpty()) continue
                        val value = pair.substringAfter('=', "").trim()
                        add(listOf(".$host", "TRUE", "/", "FALSE", NO_EXPIRY, name, value).joinToString("\t"))
                    }
                }
            }
        target.writeText(lines.joinToString("\n", postfix = "\n"))
    }

    private companion object {
        const val FILE_NAME = "cookies.txt"
        const val HEADER = "# Netscape HTTP Cookie File"
        const val NO_EXPIRY = "0"
    }
}
