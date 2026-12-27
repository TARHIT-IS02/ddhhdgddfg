package com.tzerone.tznotes.ui.screens

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

internal object SmartListContinuation {
    private val NUMBERED_ITEM_REGEX = Regex("""^([ \t]*)(\d+)\.(?:[\s\u00A0]+(.*)|)$""")

    /**
     * Handles both Enter-key continuation and avoiding duplicate spaces when landing
     * on an existing numbered list item prefix (e.g. pressing Enter then Space after `2.`).
     */
    fun applySmartEdit(previous: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        val afterEnter = applyIfEnterInserted(previous, incoming)
        if (afterEnter !== incoming) return afterEnter

        // If user pressed Space right after landing at the end of an existing `N. ` prefix,
        // avoid inserting a double space or breaking the existing numbered entry.
        if (incoming.selection.collapsed &&
            previous.selection.collapsed &&
            incoming.text.length == previous.text.length + 1 &&
            incoming.selection.start == previous.selection.start + 1
        ) {
            val insertPos = previous.selection.start
            if (insertPos in 1..incoming.text.lastIndex &&
                incoming.text[insertPos] == ' ' &&
                previous.text.getOrNull(insertPos - 1) == ' '
            ) {
                val lineStart = previous.text.lastIndexOf('\n', startIndex = (insertPos - 1).coerceAtLeast(0))
                    .let { if (it == -1) 0 else it + 1 }
                val lineBeforeCursor = previous.text.substring(lineStart, insertPos)
                if (NUMBERED_ITEM_REGEX.matches(lineBeforeCursor) && lineBeforeCursor.trimEnd().endsWith(".")) {
                    val hasFollowingText = insertPos < previous.text.length && previous.text[insertPos] != '\n'
                    if (!hasFollowingText) {
                        return TextFieldValue(
                            text = previous.text,
                            selection = TextRange(insertPos),
                            composition = null
                        )
                    }
                }
            }
        }
        return incoming
    }

    fun applyIfEnterInserted(previous: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        if (!incoming.selection.collapsed) return incoming

        val cursor = incoming.selection.start
        if (cursor <= 0 || cursor > incoming.text.length) return incoming
        if (incoming.text[cursor - 1] != '\n') return incoming

        val selStart = previous.selection.min.coerceIn(0, previous.text.length)
        val selEnd = previous.selection.max.coerceIn(selStart, previous.text.length)
        val afterSlice = previous.text.substring(selEnd)
        val incomingAfter = incoming.text.substring(cursor)

        // Verify this edit actually represents inserting a newline before `cursor`:
        // either an exact single-newline edit, or an IME composing-word commit + newline where trailing text is unchanged
        val expectedLength = previous.text.length - (selEnd - selStart) + 1
        val isExactEnter = incoming.text.length == expectedLength &&
            incoming.selection.start == selStart + 1 &&
            incoming.text.startsWith(previous.text.substring(0, selStart)) &&
            incomingAfter == afterSlice
        val isImeCommitEnter = incoming.text.count { it == '\n' } > previous.text.count { it == '\n' } &&
            incomingAfter == afterSlice

        if (!isExactEnter && !isImeCommitEnter) return incoming

        val newlineIdx = cursor - 1
        val lineStart = if (newlineIdx == 0) {
            0
        } else {
            val prevNewline = incoming.text.lastIndexOf('\n', startIndex = newlineIdx - 1)
            if (prevNewline == -1) 0 else prevNewline + 1
        }
        val completedLine = incoming.text.substring(lineStart, newlineIdx)

        val itemMatch = NUMBERED_ITEM_REGEX.matchEntire(completedLine) ?: return incoming
        val indent = itemMatch.groupValues[1]
        val currentNumber = itemMatch.groupValues[2].toLongOrNull() ?: return incoming
        if (currentNumber < 0L || currentNumber > 99999L) return incoming
        val nextNumber = currentNumber + 1L

        // Look ahead to see if the next numbered entry (e.g. `3.`) already exists right below.
        // If it does, continue directly onto that existing entry without duplicating or restarting!
        val existingNext = findExistingNextItem(incomingAfter, indent, nextNumber)
        if (existingNext != null) {
            val beforeNewlineInclusive = incoming.text.substring(0, cursor)
            val updatedAfter = if (existingNext.needsSpace) {
                incomingAfter.substring(0, existingNext.prefixEndOffset) +
                    " " +
                    incomingAfter.substring(existingNext.prefixEndOffset)
            } else {
                incomingAfter
            }
            val targetOffsetInAfter = if (existingNext.hasBodyText) {
                existingNext.lineEndOffset + (if (existingNext.needsSpace) 1 else 0)
            } else {
                existingNext.prefixEndOffset + (if (existingNext.needsSpace) 1 else 0)
            }
            val finalText = beforeNewlineInclusive + updatedAfter
            val finalCursor = (beforeNewlineInclusive.length + targetOffsetInAfter).coerceIn(0, finalText.length)
            return TextFieldValue(
                text = finalText,
                selection = TextRange(finalCursor),
                composition = null
            )
        }

        val nextPrefix = "$indent$nextNumber. "
        val beforeNewlineInclusive = incoming.text.substring(0, cursor)
        val continuedText = beforeNewlineInclusive + nextPrefix + incomingAfter
        val nextCursor = (beforeNewlineInclusive.length + nextPrefix.length).coerceIn(0, continuedText.length)
        return TextFieldValue(
            text = continuedText,
            selection = TextRange(nextCursor),
            composition = null
        )
    }

    private data class ExistingNextItem(
        val prefixEndOffset: Int,
        val lineEndOffset: Int,
        val hasBodyText: Boolean,
        val needsSpace: Boolean
    )

    private fun findExistingNextItem(
        afterText: String,
        expectedIndent: String,
        expectedNumber: Long
    ): ExistingNextItem? {
        if (afterText.isEmpty()) return null
        var pos = 0
        var skippedBlank = 0
        while (pos <= afterText.length && skippedBlank <= 1) {
            val nextBreak = afterText.indexOf('\n', pos)
            val lineEnd = if (nextBreak == -1) afterText.length else nextBreak
            val line = afterText.substring(pos, lineEnd)
            if (line.isBlank()) {
                skippedBlank++
                if (nextBreak == -1) return null
                pos = nextBreak + 1
                continue
            }
            val match = NUMBERED_ITEM_REGEX.matchEntire(line) ?: return null
            val indent = match.groupValues[1]
            val num = match.groupValues[2].toLongOrNull() ?: return null
            if (indent != expectedIndent || num != expectedNumber) return null

            val numberPrefix = "$indent$expectedNumber."
            val hasTrailingSpace = line.length > numberPrefix.length &&
                (line[numberPrefix.length] == ' ' || line[numberPrefix.length] == '\t' || line[numberPrefix.length] == '\u00A0')
            val bodyText = match.groupValues[3]
            val prefixEnd = pos + numberPrefix.length + (if (hasTrailingSpace) 1 else 0)
            return ExistingNextItem(
                prefixEndOffset = prefixEnd,
                lineEndOffset = lineEnd,
                hasBodyText = bodyText.isNotEmpty(),
                needsSpace = !hasTrailingSpace
            )
        }
        return null
    }
}
