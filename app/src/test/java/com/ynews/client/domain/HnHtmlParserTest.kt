package com.ynews.client.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HnHtmlParserTest {

    @Test
    fun `decodes named and numeric html entities without double unescaping`() {
        val html = "Tom &amp; Jerry &lt;3 &gt; &quot;hi&quot; &#x27;ok&#x27; &#62; &amp;lt;tag&amp;gt;"
        val parsed = HnHtmlParser.parse(html)
        assertEquals("Tom & Jerry <3 > \"hi\" 'ok' > &lt;tag&gt;", parsed.text)
    }

    @Test
    fun `handles paragraph breaks cleanly without leading or trailing newlines`() {
        val html = "<p>First paragraph.<p>Second paragraph.</p><p>Third paragraph."
        val parsed = HnHtmlParser.parse(html)
        assertEquals("First paragraph.\n\nSecond paragraph.\n\nThird paragraph.", parsed.text)
    }

    @Test
    fun `parses anchor links with decoded href and url annotation`() {
        val html = """Read <a href="https://example.com/a?x=1&amp;y=2" rel="nofollow">the docs</a> now."""
        val parsed = HnHtmlParser.parse(
            html = html,
            style = HnHtmlStyle(linkColor = Color.Blue),
        )
        assertEquals("Read the docs now.", parsed.text)
        val links = parsed.getLinkAnnotations(0, parsed.text.length)
        assertEquals(1, links.size)
        val urlAnnotation = links.first().item as LinkAnnotation.Url
        assertEquals("https://example.com/a?x=1&y=2", urlAnnotation.url)
        assertEquals("the docs", parsed.text.substring(links.first().start, links.first().end))
    }

    @Test
    fun `applies italic and monospace spans for i, code, and pre tags`() {
        val html = "<i>italic</i> and <code>val x = 1</code><pre><code>fun main() {}</code></pre>"
        val parsed = HnHtmlParser.parse(html)
        assertEquals("italic and val x = 1\n\nfun main() {}", parsed.text)

        val hasItalic = parsed.spanStyles.any {
            it.item.fontStyle == FontStyle.Italic &&
                parsed.text.substring(it.start, it.end) == "italic"
        }
        val hasInlineCode = parsed.spanStyles.any {
            it.item.fontFamily == FontFamily.Monospace &&
                parsed.text.substring(it.start, it.end) == "val x = 1"
        }
        val hasPreCode = parsed.spanStyles.any {
            it.item.fontFamily == FontFamily.Monospace &&
                parsed.text.substring(it.start, it.end).contains("fun main() {}")
        }
        assertTrue(hasItalic)
        assertTrue(hasInlineCode)
        assertTrue(hasPreCode)
    }

    @Test
    fun `styles quote lines beginning with greater-than outside pre blocks`() {
        val quoteColor = Color(0xFF6E6E68)
        val html = "&gt; quoted line<p>normal reply"
        val parsed = HnHtmlParser.parse(
            html = html,
            style = HnHtmlStyle(quoteColor = quoteColor),
        )
        assertEquals("> quoted line\n\nnormal reply", parsed.text)
        val hasQuoteSpan = parsed.spanStyles.any {
            it.item.color == quoteColor &&
                parsed.text.substring(it.start, it.end) == "> quoted line"
        }
        assertTrue(hasQuoteSpan)
    }

    @Test
    fun `handles malformed and unclosed tags gracefully`() {
        val html = "<p>Start <i>unclosed <b>bold <a href=\"https://example.com\">link"
        val parsed = HnHtmlParser.parse(html)
        assertEquals("Start unclosed bold link", parsed.text)
        assertEquals(1, parsed.getLinkAnnotations(0, parsed.text.length).size)
    }

    @Test
    fun `returns empty string for null or blank input`() {
        assertEquals("", HnHtmlParser.parse(null).text)
        assertEquals("", HnHtmlParser.parse("   ").text)
    }
}
