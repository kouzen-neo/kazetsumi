package com.kazetsumi.app.net

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * DNS-over-HTTPS for the app's own HTTP client, the Kotlin twin of
 * engine/python/kazetsumi_engine/doh.py: same servers, reached by IP address.
 */
class DohDns(
    private val bootstrap: OkHttpClient,
) : Dns {
    private val cache = ConcurrentHashMap<String, Pair<List<InetAddress>, Long>>()
    private val gson = Gson()

    override fun lookup(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        cache[hostname]?.let { (addresses, expires) -> if (expires > now) return addresses }
        val errors = mutableListOf<String>()
        for (server in SERVERS) {
            try {
                val (addresses, ttlSeconds) = query(server, hostname)
                if (addresses.isNotEmpty()) {
                    cache[hostname] = addresses to now + ttlSeconds * MILLIS_PER_SECOND
                    return addresses
                }
                errors += "$server: no A record"
            } catch (e: IOException) {
                errors += "$server: ${e.message}"
            } catch (e: JsonParseException) {
                errors += "$server: ${e.message}"
            }
        }
        Log.w(TAG, "DoH lookup failed for $hostname: $errors")
        throw UnknownHostException("DoH lookup failed for $hostname")
    }

    private fun query(
        server: String,
        hostname: String,
    ): Pair<List<InetAddress>, Long> {
        val url =
            server
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("name", hostname)
                .addQueryParameter("type", "A")
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("accept", "application/dns-json")
                .build()
        val body =
            bootstrap.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.string() ?: throw IOException("empty answer")
            }
        val answer = gson.fromJson(body, DohAnswer::class.java) ?: throw IOException("empty answer")
        val records = answer.answer.orEmpty().filter { it.type == RECORD_TYPE_A && it.data != null }
        val addresses = records.map { InetAddress.getByName(it.data) }
        val ttl = (records.minOfOrNull { it.ttl ?: MIN_CACHE_SECONDS } ?: MIN_CACHE_SECONDS).coerceAtLeast(MIN_CACHE_SECONDS)
        return addresses to ttl
    }

    private companion object {
        const val TAG = "DohDns"
        val SERVERS = listOf("https://1.1.1.1/dns-query", "https://8.8.8.8/resolve")
        const val RECORD_TYPE_A = 1
        const val MIN_CACHE_SECONDS = 60L
        const val MILLIS_PER_SECOND = 1000L
    }
}

internal data class DohAnswer(
    @SerializedName("Answer") val answer: List<DohRecord>? = null,
)

internal data class DohRecord(
    val type: Int? = null,
    val data: String? = null,
    @SerializedName("TTL") val ttl: Long? = null,
)
