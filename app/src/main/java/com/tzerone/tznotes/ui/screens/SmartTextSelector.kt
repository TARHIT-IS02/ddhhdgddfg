package com.tzerone.tznotes.ui.screens

import androidx.compose.ui.text.TextRange

internal object SmartTextSelector {
    private val MATCHING_DELIMITERS = mapOf(
        '"' to '"',
        '\'' to '\'',
        '`' to '`',
        '“' to '”',
        '‘' to '’',
        '(' to ')',
        '[' to ']',
        '{' to '}',
        '<' to '>'
    )

    private fun isCombiningMark(c: Char): Boolean {
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() ||
            t == Character.COMBINING_SPACING_MARK.toInt() ||
            t == Character.ENCLOSING_MARK.toInt()
    }

    private fun isWordChar(c: Char): Boolean =
        c.isLetterOrDigit() || c == '_' || isCombiningMark(c)

    fun findDoubleTapSelection(text: String, rawOffset: Int): TextRange {
        if (text.isEmpty()) return TextRange.Zero
        var target = rawOffset.coerceIn(0, text.lastIndex)

        if (text[target].isWhitespace() && target > 0 && !text[target - 1].isWhitespace()) {
            target -= 1
        }

        if (text[target].isWhitespace()) {
            if (text[target] == '\n' || text[target] == '\r') {
                return TextRange(target, target)
            }
            var start = target
            while (start > 0 && text[start - 1].isWhitespace() &&
                text[start - 1] != '\n' && text[start - 1] != '\r'
            ) {
                start--
            }
            var end = target + 1
            while (end < text.length && text[end].isWhitespace() &&
                text[end] != '\n' && text[end] != '\r'
            ) {
                end++
            }
            return TextRange(start, end)
        }

        val ch = text[target]
        if (ch !in MATCHING_DELIMITERS.keys && ch !in MATCHING_DELIMITERS.values) {
            var l = target - 1
            while (l >= 0 && !text[l].isWhitespace()) {
                val expectedClose = MATCHING_DELIMITERS[text[l]]
                if (expectedClose != null) {
                    var r = target + 1
                    while (r < text.length && !text[r].isWhitespace()) {
                        if (text[r] == expectedClose) {
                            if (r > l + 1) {
                                return TextRange(l + 1, r)
                            }
                            break
                        }
                        r++
                    }
                    break
                }
                l--
            }
        }

        if (isWordChar(ch)) {
            var start = target
            while (start > 0) {
                val prev = text[start - 1]
                if (isWordChar(prev)) {
                    start--
                } else if ((prev == '\'' || prev == '’') && start >= 2 && isWordChar(text[start - 2])) {
                    start--
                } else {
                    break
                }
            }
            var end = target + 1
            while (end < text.length) {
                val next = text[end]
                if (isWordChar(next)) {
                    end++
                } else if ((next == '\'' || next == '’') && end + 1 < text.length && isWordChar(text[end + 1])) {
                    end++
                } else {
                    break
                }
            }
            return TextRange(start, end)
        }

        if (ch.isLowSurrogate() && target > 0 && text[target - 1].isHighSurrogate()) {
            return TextRange(target - 1, target + 1)
        }
        if (ch.isHighSurrogate() && target + 1 < text.length && text[target + 1].isLowSurrogate()) {
            return TextRange(target, target + 2)
        }

        return TextRange(target, target + 1)
    }
}
