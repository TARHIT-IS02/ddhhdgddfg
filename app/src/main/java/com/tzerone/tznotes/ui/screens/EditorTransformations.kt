package com.tzerone.tznotes.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.domain.TextMatchRange

internal class SearchHighlightTransformation(
    private val ranges: List<TextMatchRange>,
    private val highlightBg: Color,
    private val highlightText: Color
) : VisualTransformation {
    private var cachedInput: AnnotatedString? = null
    private var cachedOutput: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        cachedOutput?.let { if (cachedInput == text) return it }
        return build(text).also {
            cachedInput = text
            cachedOutput = it
        }
    }

    private fun build(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(text.text)
            for (r in ranges) {
                val s = r.start.coerceIn(0, text.text.length)
                val e = r.end.coerceIn(0, text.text.length)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightText
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

internal class MarkdownPreviewTransformation(
    private val enabled: Boolean,
    private val normalTextColor: Color,
    private val mutedTextColor: Color,
    private val listNumberColor: Color,
    private val codeSurfaceColor: Color,
    private val searchRanges: List<TextMatchRange>,
    private val highlightBg: Color,
    private val highlightText: Color
) : VisualTransformation {
    private var cachedInput: AnnotatedString? = null
    private var cachedOutput: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        cachedOutput?.let { if (cachedInput == text) return it }
        return build(text).also {
            cachedInput = text
            cachedOutput = it
        }
    }

    private fun build(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (!enabled && searchRanges.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(raw)
            if (enabled && raw.isNotEmpty()) {
                var offset = 0
                val rawLen = raw.length
                while (offset <= rawLen) {
                    val nextBreak = raw.indexOf('\n', offset)
                    val lineEnd = if (nextBreak < 0) rawLen else nextBreak
                    val lineLen = lineEnd - offset
                    if (lineLen > 0) {
                        val line = raw.subSequence(offset, lineEnd)
                        val headingMatch = HEADING_REGEX.matchEntire(line)
                        if (headingMatch != null) {
                            val hashes = headingMatch.groupValues[1]
                            val sizeSp = when (hashes.length) {
                                1 -> 20f
                                2 -> 18f
                                else -> 16.5f
                            }
                            addStyle(
                                SpanStyle(fontWeight = FontWeight.Bold, fontSize = sizeSp.sp, color = normalTextColor),
                                start = offset,
                                end = offset + lineLen
                            )
                            addStyle(
                                SpanStyle(color = mutedTextColor, fontWeight = FontWeight.Medium),
                                start = offset,
                                end = (offset + hashes.length).coerceAtMost(offset + lineLen)
                            )
                        } else {
                            val orderedMatch = ORDERED_LIST_REGEX.matchEntire(line)
                            if (orderedMatch != null) {
                                val indentLen = orderedMatch.groupValues[1].length
                                val numLen = orderedMatch.groupValues[2].length
                                val numStart = offset + indentLen
                                val numEnd = (numStart + numLen).coerceAtMost(offset + lineLen)
                                if (numEnd > numStart) {
                                    addStyle(
                                        SpanStyle(
                                            color = listNumberColor,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        start = numStart,
                                        end = numEnd
                                    )
                                }
                            } else {
                                val bulletMatch = BULLET_LIST_REGEX.matchEntire(line)
                                if (bulletMatch != null) {
                                    val indentLen = bulletMatch.groupValues[1].length
                                    val markerLen = bulletMatch.groupValues[2].length
                                    val mStart = offset + indentLen
                                    val mEnd = (mStart + markerLen).coerceAtMost(offset + lineLen)
                                    if (mEnd > mStart) {
                                        addStyle(
                                            SpanStyle(
                                                color = listNumberColor,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            start = mStart,
                                            end = mEnd
                                        )
                                    }
                                } else if (line.trimStart().startsWith("> ")) {
                                    addStyle(
                                        SpanStyle(color = mutedTextColor, fontStyle = FontStyle.Italic),
                                        start = offset,
                                        end = offset + lineLen
                                    )
                                }
                            }
                        }

                        if (line.contains('*')) {
                            for (m in BOLD_REGEX.findAll(line)) {
                                addStyle(
                                    SpanStyle(fontWeight = FontWeight.Bold),
                                    start = offset + m.range.first,
                                    end = offset + m.range.last + 1
                                )
                            }
                            for (m in ITALIC_REGEX.findAll(line)) {
                                addStyle(
                                    SpanStyle(fontStyle = FontStyle.Italic),
                                    start = offset + m.range.first,
                                    end = offset + m.range.last + 1
                                )
                            }
                        }
                        if (line.contains('`')) {
                            for (m in INLINE_CODE_REGEX.findAll(line)) {
                                addStyle(
                                    SpanStyle(
                                        fontFamily = FontFamily.Monospace,
                                        background = codeSurfaceColor
                                    ),
                                    start = offset + m.range.first,
                                    end = offset + m.range.last + 1
                                )
                            }
                        }
                    }
                    if (nextBreak < 0) break
                    offset = nextBreak + 1
                }
            }

            for (r in searchRanges) {
                val s = r.start.coerceIn(0, raw.length)
                val e = r.end.coerceIn(0, raw.length)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightText
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }

    companion object {
        private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
        private val ORDERED_LIST_REGEX = Regex("""^(\s*)(\d+[.)])(\s+)(.*)$""")
        private val BULLET_LIST_REGEX = Regex("""^(\s*)([-*•])(\s+)(.*)$""")
        private val BOLD_REGEX = Regex("""\*\*[^*\n]+\*\*""")
        private val ITALIC_REGEX = Regex("""(?<!\*)\*[^*\n]+\*(?!\*)""")
        private val INLINE_CODE_REGEX = Regex("""`[^`\n]+`""")
    }
}
