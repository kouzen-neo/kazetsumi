package com.kazetsumi.app.ui.browse

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/**
 * The small Markdown subset MangaDex descriptions use: `[label](url)` links, `**bold**`,
 * `*italic*` / `_italic_`, `---` rules and backslash escapes. Anything else stays plain text.
 */
object MangaDexMarkdown {
    private val token = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)|\*\*(.+?)\*\*|(?<![\w*])[*_](?![\s*_])(.+?)(?<![\s*_])[*_](?![\w*])""")
    private val rule = Regex("""^\s*([-_*])\1{2,}\s*$""", RegexOption.MULTILINE)
    private val escape = Regex("""\\([\\`*_{}\[\]()#+\-.!])""")
    private val blankRuns = Regex("""\n{3,}""")

    fun render(
        source: String,
        linkStyle: SpanStyle,
    ): AnnotatedString {
        val text = blankRuns.replace(rule.replace(source, ""), "\n\n").trim()
        return buildAnnotatedString {
            var index = 0
            for (match in token.findAll(text)) {
                append(unescape(text.substring(index, match.range.first)))
                val (label, url, bold, italic) = match.destructured
                when {
                    url.isNotEmpty() ->
                        withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) { append(unescape(label)) }
                    bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(unescape(bold)) }
                    else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(unescape(italic)) }
                }
                index = match.range.last + 1
            }
            append(unescape(text.substring(index)))
        }
    }

    private fun unescape(text: String) = escape.replace(text, "$1")
}
