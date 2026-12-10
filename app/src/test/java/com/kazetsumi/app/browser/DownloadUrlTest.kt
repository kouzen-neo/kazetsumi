package com.kazetsumi.app.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadUrlTest {
    @Test
    fun mobileHostAddsTheDesktopAddress() {
        assertEquals(
            listOf(
                "https://m.webtoons.com/en/romance/some-title/list?title_no=1",
                "https://www.webtoons.com/en/romance/some-title/list?title_no=1",
            ),
            DownloadUrl.candidates("https://m.webtoons.com/en/romance/some-title/list?title_no=1"),
        )
    }

    @Test
    fun otherAddressesStayAlone() {
        assertEquals(listOf("https://weebcentral.com/series/1"), DownloadUrl.candidates("https://weebcentral.com/series/1"))
        assertEquals(listOf("https://mangadex.org/title/x"), DownloadUrl.candidates("https://mangadex.org/title/x"))
        assertEquals(listOf("not a url"), DownloadUrl.candidates("not a url"))
    }
}
