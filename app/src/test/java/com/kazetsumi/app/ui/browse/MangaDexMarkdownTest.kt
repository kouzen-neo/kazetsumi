package com.kazetsumi.app.ui.browse

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class MangaDexMarkdownTest {
    private fun render(text: String) = MangaDexMarkdown.render(text, SpanStyle())

    @Test
    fun linksBecomeLabelsWithUrls() {
        val result = render("Read on [K MANGA](https://kmanga.kodansha.com/title/1) (U.S. Only)")
        assertEquals("Read on K MANGA (U.S. Only)", result.text)
        val link = result.getLinkAnnotations(0, result.length).single()
        assertEquals("https://kmanga.kodansha.com/title/1", (link.item as LinkAnnotation.Url).url)
        assertEquals("K MANGA", result.text.substring(link.start, link.end))
    }

    @Test
    fun boldRulesAndEscapesAreCleaned() {
        val result = render("He became a slime!\n\n---\n**Links:**\n- Volume 1\\.5")
        assertEquals("He became a slime!\n\nLinks:\n- Volume 1.5", result.text)
    }

    @Test
    fun italicsButNotSnakeCaseOrLoneStars() {
        assertEquals("a quiet day", render("a *quiet* day").text)
        assertEquals("file_name_here 5 * 3", render("file_name_here 5 * 3").text)
    }
}
