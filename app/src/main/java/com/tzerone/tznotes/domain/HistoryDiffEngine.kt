package com.tzerone.tznotes.domain

import kotlin.math.min

enum class DiffKind {
    UNCHANGED,
    MODIFIED,
    ADDED,
    REMOVED
}

data class DiffSegment(
    val text: String,
    val kind: DiffKind
)

data class DiffStats(
    val modifiedCount: Int,
    val addedCount: Int,
    val removedCount: Int
) {
    val hasChanges: Boolean
        get() = modifiedCount > 0 || addedCount > 0 || removedCount > 0
}

data class DiffResult(
    val segments: List<DiffSegment>,
    val stats: DiffStats
)

/**
 * Word-preserving diff engine comparing an older history snapshot against the current note.
 *
 * - Identical text -> [DiffKind.UNCHANGED]
 * - Replaced/changed words in the same slot -> [DiffKind.MODIFIED]
 * - Purely newly added words/characters -> [DiffKind.ADDED]
 * - Deleted words from the old snapshot -> [DiffKind.REMOVED]
 */
object HistoryDiffEngine {

    private const val MAX_DP_CELLS = 250_000
    private val TOKEN_REGEX = Regex("\\S+|\\s+")

    fun diff(oldText: String, newText: String): DiffResult {
        if (oldText == newText) {
            return if (newText.isEmpty()) {
                DiffResult(emptyList(), DiffStats(0, 0, 0))
            } else {
                DiffResult(
                    segments = listOf(DiffSegment(newText, DiffKind.UNCHANGED)),
                    stats = DiffStats(0, 0, 0)
                )
            }
        }
        if (oldText.isEmpty()) {
            val count = countWordTokens(newText)
            return DiffResult(
                segments = listOf(DiffSegment(newText, DiffKind.ADDED)),
                stats = DiffStats(modifiedCount = 0, addedCount = count, removedCount = 0)
            )
        }
        if (newText.isEmpty()) {
            val count = countWordTokens(oldText)
            return DiffResult(
                segments = listOf(DiffSegment(oldText, DiffKind.REMOVED)),
                stats = DiffStats(modifiedCount = 0, addedCount = 0, removedCount = count)
            )
        }

        val oldTokens = tokenize(oldText)
        val newTokens = tokenize(newText)

        // Trim common prefix and suffix to keep DP matrix tiny on typical edits.
        var prefixLen = 0
        val minLen = min(oldTokens.size, newTokens.size)
        while (prefixLen < minLen && oldTokens[prefixLen] == newTokens[prefixLen]) {
            prefixLen++
        }

        var oldEnd = oldTokens.size
        var newEnd = newTokens.size
        while (oldEnd > prefixLen && newEnd > prefixLen &&
            oldTokens[oldEnd - 1] == newTokens[newEnd - 1]
        ) {
            oldEnd--
            newEnd--
        }

        val prefixTokens = oldTokens.subList(0, prefixLen)
        val suffixTokens = oldTokens.subList(oldEnd, oldTokens.size)
        val oldMid = oldTokens.subList(prefixLen, oldEnd)
        val newMid = newTokens.subList(prefixLen, newEnd)

        val rawSegments = ArrayList<DiffSegment>()
        if (prefixTokens.isNotEmpty()) {
            rawSegments.add(DiffSegment(prefixTokens.joinToString(""), DiffKind.UNCHANGED))
        }

        val dpCells = oldMid.size.toLong() * newMid.size.toLong()
        val middleSegments = when {
            oldMid.isEmpty() && newMid.isNotEmpty() -> {
                listOf(DiffSegment(newMid.joinToString(""), DiffKind.ADDED))
            }
            newMid.isEmpty() && oldMid.isNotEmpty() -> {
                listOf(DiffSegment(oldMid.joinToString(""), DiffKind.REMOVED))
            }
            dpCells <= MAX_DP_CELLS -> {
                computeLcsSegments(oldMid, newMid)
            }
            else -> {
                // Safe fallback for very large notes: classify middle as modified replacement.
                listOf(DiffSegment(newMid.joinToString(""), DiffKind.MODIFIED))
            }
        }
        rawSegments.addAll(middleSegments)

        if (suffixTokens.isNotEmpty()) {
            rawSegments.add(DiffSegment(suffixTokens.joinToString(""), DiffKind.UNCHANGED))
        }

        val merged = mergeAdjacent(rawSegments)
        var modifiedCount = 0
        var addedCount = 0
        var removedCount = 0
        for (seg in merged) {
            val words = countWordTokens(seg.text)
            when (seg.kind) {
                DiffKind.MODIFIED -> modifiedCount += words
                DiffKind.ADDED -> addedCount += words
                DiffKind.REMOVED -> removedCount += words
                DiffKind.UNCHANGED -> Unit
            }
        }
        return DiffResult(
            segments = merged,
            stats = DiffStats(modifiedCount, addedCount, removedCount)
        )
    }

    private enum class OpType { EQUAL, DELETE, INSERT }
    private data class Op(val type: OpType, val token: String)

    private fun computeLcsSegments(oldMid: List<String>, newMid: List<String>): List<DiffSegment> {
        val m = oldMid.size
        val n = newMid.size
        val dp = Array(m + 1) { IntArray(n + 1) }

        for (i in m - 1 downTo 0) {
            val oi = oldMid[i]
            val row = dp[i]
            val nextRow = dp[i + 1]
            for (j in n - 1 downTo 0) {
                row[j] = if (oi == newMid[j]) {
                    nextRow[j + 1] + 1
                } else {
                    val down = nextRow[j]
                    val right = row[j + 1]
                    if (down >= right) down else right
                }
            }
        }

        val ops = ArrayList<Op>(m + n)
        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                oldMid[i] == newMid[j] -> {
                    ops.add(Op(OpType.EQUAL, newMid[j]))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    ops.add(Op(OpType.DELETE, oldMid[i]))
                    i++
                }
                else -> {
                    ops.add(Op(OpType.INSERT, newMid[j]))
                    j++
                }
            }
        }
        while (i < m) {
            ops.add(Op(OpType.DELETE, oldMid[i]))
            i++
        }
        while (j < n) {
            ops.add(Op(OpType.INSERT, newMid[j]))
            j++
        }

        // Convert runs of DELETE + INSERT into MODIFIED segments (showing the updated text highlighted).
        // Pure INSERT runs become ADDED (faded text).
        // Pure DELETE runs become REMOVED (muted strikethrough).
        val out = ArrayList<DiffSegment>()
        var idx = 0
        while (idx < ops.size) {
            val op = ops[idx]
            if (op.type == OpType.EQUAL) {
                val sb = StringBuilder()
                while (idx < ops.size && ops[idx].type == OpType.EQUAL) {
                    sb.append(ops[idx].token)
                    idx++
                }
                out.add(DiffSegment(sb.toString(), DiffKind.UNCHANGED))
            } else {
                val deleted = StringBuilder()
                val inserted = StringBuilder()
                while (idx < ops.size && ops[idx].type != OpType.EQUAL) {
                    if (ops[idx].type == OpType.DELETE) {
                        deleted.append(ops[idx].token)
                    } else {
                        inserted.append(ops[idx].token)
                    }
                    idx++
                }
                val delStr = deleted.toString()
                val insStr = inserted.toString()
                val hasDelWord = delStr.any { !it.isWhitespace() }
                val hasInsWord = insStr.any { !it.isWhitespace() }

                when {
                    hasDelWord && hasInsWord -> {
                        // Words were replaced/changed -> highlight with theme color.
                        out.add(DiffSegment(insStr, DiffKind.MODIFIED))
                    }
                    hasInsWord -> {
                        // Purely newly added text -> render faded/muted.
                        out.add(DiffSegment(insStr, DiffKind.ADDED))
                    }
                    hasDelWord -> {
                        // Purely removed text -> subtle strikethrough.
                        out.add(DiffSegment(delStr, DiffKind.REMOVED))
                    }
                    insStr.isNotEmpty() -> {
                        out.add(DiffSegment(insStr, DiffKind.UNCHANGED))
                    }
                }
            }
        }
        return out
    }

    private fun tokenize(text: String): List<String> =
        TOKEN_REGEX.findAll(text).map { it.value }.toList()

    private fun countWordTokens(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    private fun mergeAdjacent(input: List<DiffSegment>): List<DiffSegment> {
        if (input.size <= 1) return input
        val merged = ArrayList<DiffSegment>(input.size)
        for (seg in input) {
            if (seg.text.isEmpty()) continue
            val last = merged.lastOrNull()
            if (last != null && last.kind == seg.kind) {
                merged[merged.lastIndex] = DiffSegment(last.text + seg.text, last.kind)
            } else {
                merged.add(seg)
            }
        }
        return merged
    }
}
