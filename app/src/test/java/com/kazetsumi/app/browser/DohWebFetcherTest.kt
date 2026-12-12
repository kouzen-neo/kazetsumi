package com.kazetsumi.app.browser

import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DohWebFetcherTest {
    @Test
    fun reroutingAHostAlsoCoversItsSubdomains() {
        val fetcher = DohWebFetcher { OkHttpClient() }
        assertTrue(fetcher.reroute("Example.Org"))
        assertTrue(fetcher.isRerouted("example.org"))
        assertTrue(fetcher.isRerouted("i.example.org"))
        assertTrue(fetcher.isRerouted("cdn.static.example.org"))
        assertFalse(fetcher.isRerouted("notexample.org"))
        assertFalse(fetcher.isRerouted(null))
        fetcher.forget("example.org")
        assertFalse(fetcher.isRerouted("i.example.org"))
    }
}
