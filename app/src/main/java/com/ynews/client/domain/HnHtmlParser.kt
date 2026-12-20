package com.ynews.client.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale

data class HnHtmlStyle(
    val linkColor: Color = Color(0xFFD95300),
    val quoteColor: Color = Color(0xFF6E6E68),
    val codeBackground: Color = Color(0x18808080),
    val codeTextColor: Color = Color.Unspecified,
)

object HnHtmlParser {

    private val HREF_REGEX = Regex(
        pattern = """href\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        option = RegexOption.IGNORE_CASE,
    )

    private val ENTITY_REGEX = Regex("""&(?:#x([0-9a-fA-F]+)|#(\d+)|([a-zA-Z]+));""")

    private data class OpenSpan(
        val tag: String,
        val start: Int,
        val href: String? = null,
    )

    fun parse(
        html: String?,
        style: HnHtmlStyle = HnHtmlStyle(),
        onLinkClick: ((String) -> Unit)? = null,
    ): AnnotatedString {
        if (html.isNullOrBlank()) return AnnotatedString("")

        val input = html.replace("\r\n", "\n").replace('\r', '\n')
        val output = StringBuilder(input.length)
        val openSpans = ArrayList<OpenSpan>()
        val finishedSpans = ArrayList<Triple<OpenSpan, Int, Int>>()
        val preRanges = ArrayList<IntRange>()

        var preDepth = 0
        var preStart = -1
        var index = 0

        fun appendParagraphBreak() {
            val trimmedLen = output.length
            var trailingNewlines = 0
            var pos = trimmedLen - 1
            while (pos >= 0 && output[pos] == '\n') {
                trailingNewlines++
                pos--
            }
            if (pos < 0) return
            when (trailingNewlines) {
                0 -> output.append("\n\n")
                1 -> output.append('\n')
            }
        }

        fun appendSingleNewline() {
            if (output.isEmpty()) return
            if (output[output.length - 1] != '\n') {
                output.append('\n')
            }
        }

        fun closeTag(tag: String) {
            for (i in openSpans.lastIndex downTo 0) {
                if (openSpans[i].tag == tag) {
                    val span = openSpans.removeAt(i)
                    if (output.length > span.start) {
                        finishedSpans.add(Triple(span, span.start, output.length))
                    }
                    break
                }
            }
        }

        while (index < input.length) {
            val ch = input[index]
            if (ch == '<') {
                val closeIdx = input.indexOf('>', index + 1)
                if (closeIdx == -1) {
                    output.append(input.substring(index))
                    break
                }
                val rawTag = input.substring(index + 1, closeIdx).trim()
                if (rawTag.isEmpty()) {
                    index = closeIdx + 1
                    continue
                }

                val isClosing = rawTag.startsWith('/')
                val isSelfClosing = rawTag.endsWith('/')
                val body = rawTag
                    .removePrefix("/")
                    .removeSuffix("/")
                    .trim()
                val spaceIdx = body.indexOfFirst { it.isWhitespace() }
                val tagName = (if (spaceIdx == -1) body else body.substring(0, spaceIdx))
                    .lowercase(Locale.ROOT)
                val attrs = if (spaceIdx == -1) "" else body.substring(spaceIdx + 1)

                when (tagName) {
                    "p" -> {
                        if (isClosing) {
                            appendParagraphBreak()
                        } else {
                            appendParagraphBreak()
                        }
                    }

                    "br" -> {
                        output.append('\n')
                    }

                    "pre" -> {
                        if (isClosing) {
                            if (preDepth > 0) {
                                preDepth--
                                if (preDepth == 0) {
                                    // Strip one trailing newline inside <pre> if present for cleaner spacing.
                                    if (output.isNotEmpty() && output[output.length - 1] == '\n') {
                                        output.setLength(output.length - 1)
                                    }
                                    if (preStart >= 0 && output.length > preStart) {
                                        preRanges.add(preStart until output.length)
                                    }
                                    preStart = -1
                                    closeTag("pre")
                                    appendParagraphBreak()
                                }
                            }
                        } else if (!isSelfClosing) {
                            appendParagraphBreak()
                            if (preDepth == 0) {
                                preStart = output.length
                            }
                            preDepth++
                            openSpans.add(OpenSpan(tag = "pre", start = output.length))
                        }
                    }

                    "code" -> {
                        if (isClosing) {
                            closeTag("code")
                        } else if (!isSelfClosing) {
                            openSpans.add(OpenSpan(tag = "code", start = output.length))
                        }
                    }

                    "i", "em" -> {
                        val normalized = "i"
                        if (isClosing) {
                            closeTag(normalized)
                        } else if (!isSelfClosing) {
                            openSpans.add(OpenSpan(tag = normalized, start = output.length))
                        }
                    }

                    "b", "strong" -> {
                        val normalized = "b"
                        if (isClosing) {
                            closeTag(normalized)
                        } else if (!isSelfClosing) {
                            openSpans.add(OpenSpan(tag = normalized, start = output.length))
                        }
                    }

                    "a" -> {
                        if (isClosing) {
                            closeTag("a")
                        } else if (!isSelfClosing) {
                            val rawHref = extractHref(attrs)
                            val decodedHref = rawHref?.let { decodeEntities(it).trim() }
                            openSpans.add(
                                OpenSpan(
                                    tag = "a",
                                    start = output.length,
                                    href = decodedHref?.ifEmpty { null },
                                ),
                            )
                        }
                    }

                    "blockquote" -> {
                        if (isClosing) {
                            appendSingleNewline()
                            closeTag("blockquote")
                        } else if (!isSelfClosing) {
                            appendParagraphBreak()
                            openSpans.add(OpenSpan(tag = "blockquote", start = output.length))
                        }
                    }

                    else -> {
                        // Ignore unknown HTML tags gracefully.
                    }
                }

                index = closeIdx + 1
            } else {
                val nextTag = input.indexOf('<', index)
                val end = if (nextTag == -1) input.length else nextTag
                val chunk = input.substring(index, end)
                output.append(decodeEntities(chunk))
                index = end
            }
        }

        // Flush any unclosed tags cleanly without crashing on malformed HTML.
        while (openSpans.isNotEmpty()) {
            val span = openSpans.removeAt(openSpans.lastIndex)
            if (span.tag == "pre" && preStart >= 0 && output.length > preStart) {
                preRanges.add(preStart until output.length)
                preStart = -1
            }
            if (output.length > span.start) {
                finishedSpans.add(Triple(span, span.start, output.length))
            }
        }

        val rawText = output.toString()
        val leadingTrim = rawText.indexOfFirst { !it.isWhitespace() }.let { if (it == -1) rawText.length else it }
        val trailingEnd = rawText.indexOfLast { !it.isWhitespace() }.let { if (it == -1) leadingTrim else it + 1 }
        if (trailingEnd <= leadingTrim) {
            return AnnotatedString("")
        }

        val trimmedText = rawText.substring(leadingTrim, trailingEnd)
        val maxLen = trimmedText.length

        return buildAnnotatedString {
            append(trimmedText)

            for ((span, rawStart, rawEnd) in finishedSpans) {
                val start = (rawStart - leadingTrim).coerceIn(0, maxLen)
                val end = (rawEnd - leadingTrim).coerceIn(0, maxLen)
                if (end <= start) continue

                when (span.tag) {
                    "i" -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                    "b" -> addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, end)
                    "code", "pre" -> addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = style.codeBackground,
                            color = style.codeTextColor,
                        ),
                        start,
                        end,
                    )

                    "blockquote" -> addStyle(
                        SpanStyle(
                            color = style.quoteColor,
                            fontStyle = FontStyle.Italic,
                        ),
                        start,
                        end,
                    )

                    "a" -> {
                        val href = span.href ?: continue
                        val linkStyles = TextLinkStyles(
                            style = SpanStyle(
                                color = style.linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        )
                        val listener = onLinkClick?.let { callback ->
                            LinkInteractionListener { callback(href) }
                        }
                        addLink(
                            url = LinkAnnotation.Url(
                                url = href,
                                styles = linkStyles,
                                linkInteractionListener = listener,
                            ),
                            start = start,
                            end = end,
                        )
                    }
                }
            }

            // Apply subtle quote styling to lines beginning with '>' outside <pre> blocks.
            val adjustedPreRanges = preRanges.mapNotNull { range ->
                val s = (range.first - leadingTrim).coerceIn(0, maxLen)
                val e = (range.last + 1 - leadingTrim).coerceIn(0, maxLen)
                if (e > s) s until e else null
            }

            var lineStart = 0
            while (lineStart < maxLen) {
                val lineBreak = trimmedText.indexOf('\n', lineStart)
                val lineEnd = if (lineBreak == -1) maxLen else lineBreak
                val inPre = adjustedPreRanges.any { lineStart >= it.first && lineStart < it.last }
                if (!inPre && lineEnd > lineStart) {
                    val firstNonSpace = (lineStart until lineEnd).firstOrNull {
                        !trimmedText[it].isWhitespace()
                    }
                    if (firstNonSpace != null && trimmedText[firstNonSpace] == '>') {
                        addStyle(
                            SpanStyle(
                                color = style.quoteColor,
                                fontStyle = FontStyle.Italic,
                            ),
                            lineStart,
                            lineEnd,
                        )
                    }
                }
                lineStart = if (lineBreak == -1) maxLen else lineBreak + 1
            }
        }
    }

    internal fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        return ENTITY_REGEX.replace(text) { match ->
            val hex = match.groupValues[1]
            val dec = match.groupValues[2]
            val named = match.groupValues[3]
            when {
                hex.isNotEmpty() -> {
                    val codePoint = hex.toIntOrNull(16)
                    codePointToString(codePoint) ?: match.value
                }

                dec.isNotEmpty() -> {
                    val codePoint = dec.toIntOrNull(10)
                    codePointToString(codePoint) ?: match.value
                }

                else -> when (named.lowercase(Locale.ROOT)) {
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "apos" -> "'"
                    "nbsp" -> " "
                    else -> match.value
                }
            }
        }
    }

    private fun codePointToString(codePoint: Int?): String? {
        if (codePoint == null || !Character.isValidCodePoint(codePoint)) return null
        return String(Character.toChars(codePoint))
    }

    private fun extractHref(attributes: String): String? {
        val match = HREF_REGEX.find(attributes) ?: return null
        return match.groupValues[1]
            .ifEmpty { match.groupValues[2] }
            .ifEmpty { match.groupValues[3] }
            .ifEmpty { null }
    }
}
