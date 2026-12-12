package com.kazetsumi.app.engine

import com.kazetsumi.source.api.IsoDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EngineProtocolTest {
    @Test
    fun parsesAChapter() {
        val line =
            """{"event": "chapter", "url": "https://example.org/c/67", "chapter": 67, """ +
                """"chapter_minor": ".5", "title": "Rain", "lang": "en", "count": 17, "date": "2026-12-11T09:53:00Z"}"""
        val event = EngineProtocol.parse(line)
        assertEquals(
            EngineEvent.Chapter(
                ChapterInfo(
                    "https://example.org/c/67",
                    "67.5",
                    "Rain",
                    "en",
                    17,
                    IsoDates.parseEpochMillis("2026-12-11T09:53:00Z"),
                ),
            ),
            event,
        )
    }

    @Test
    fun parsesAPageUrl() {
        val line =
            """{"event": "page_url", "page": 2, "count": 10, "url": "https://cdn.example.org/2.jpg", """ +
                """"headers": {"Referer": "https://example.org/c/1"}}"""
        assertEquals(
            EngineEvent.PageUrl(RemotePage(2, 10, "https://cdn.example.org/2.jpg", mapOf("Referer" to "https://example.org/c/1"))),
            EngineProtocol.parse(line),
        )
    }

    @Test
    fun parsesAPage() {
        val line = """{"event": "page", "page": 3, "count": 17, "path": "/x/3.jpg", "skipped": false, "ok": true}"""
        assertEquals(EngineEvent.Page(3, 17, "/x/3.jpg", skipped = false, ok = true), EngineProtocol.parse(line))
    }

    @Test
    fun successAndFailureResults() {
        assertEquals(EngineEvent.Result(null), EngineProtocol.parse("""{"event": "result", "ok": true}"""))
        val failed = EngineProtocol.parse("""{"event": "result", "ok": false, "kind": "blocked_tls", "message": "EOF"}""")
        assertEquals(EngineEvent.Result(EngineFailure(ErrorKind.BLOCKED_TLS, "EOF")), failed)
    }

    @Test
    fun unknownCauseFallsBackToUnknown() {
        val failed = EngineProtocol.parse("""{"event": "result", "ok": false, "kind": "new_kind", "message": "?"}""")
        assertEquals(EngineEvent.Result(EngineFailure(ErrorKind.UNKNOWN, "?")), failed)
    }

    @Test
    fun parsesSitesAndDirectories() {
        val site =
            EngineProtocol.parse(
                """{"event": "site", "site": "mangadex", "url": "https://mangadex.org", "kinds": ["chapter", "manga"]}""",
            )
        assertEquals(EngineEvent.Site(SiteInfo("mangadex", "https://mangadex.org", listOf("chapter", "manga"))), site)
        assertEquals(
            EngineEvent.Directory("/d/Aria/c067.5/"),
            EngineProtocol.parse("""{"event": "directory", "path": "/d/Aria/c067.5/"}"""),
        )
    }

    @Test
    fun ignoresNonProtocolLines() {
        assertNull(EngineProtocol.parse("weebcentral: INFO: something"))
        assertNull(EngineProtocol.parse("""{"event": "unknown"}"""))
    }

    @Test
    fun chapterNumbers() {
        assertEquals("12", EngineProtocol.chapterNumber(12.0, null))
        assertEquals("12.5", EngineProtocol.chapterNumber(12.0, ".5"))
        assertEquals("3.5", EngineProtocol.chapterNumber(3.5, ""))
        assertEquals("", EngineProtocol.chapterNumber(null, ".5"))
    }
}
