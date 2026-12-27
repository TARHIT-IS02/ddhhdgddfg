package com.tzerone.tznotes

import com.tzerone.tznotes.data.local.LocalStorage
import com.tzerone.tznotes.domain.DiffKind
import com.tzerone.tznotes.domain.HistoryDiffEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryDiffEngineTest {

    @Test
    fun maxHistoryEntries_isTen() {
        assertEquals(10, LocalStorage.MAX_HISTORY_ENTRIES)
    }

    @Test
    fun diff_identicalTextHasNoChanges() {
        val result = HistoryDiffEngine.diff("Hello world", "Hello world")
        assertFalse(result.stats.hasChanges)
        assertEquals(1, result.segments.size)
        assertEquals(DiffKind.UNCHANGED, result.segments[0].kind)
        assertEquals("Hello world", result.segments[0].text)
    }

    @Test
    fun diff_replacedWordMarkedAsModified() {
        val result = HistoryDiffEngine.diff("I love apples today", "I love mangoes today")
        assertTrue(result.stats.hasChanges)
        assertEquals(1, result.stats.modifiedCount)
        assertEquals(0, result.stats.addedCount)
        assertTrue(result.segments.any { it.kind == DiffKind.MODIFIED && it.text.contains("mangoes") })
    }

    @Test
    fun diff_newlyAddedWordsMarkedAsAdded() {
        val result = HistoryDiffEngine.diff("Hello world", "Hello world from TZ Notes")
        assertTrue(result.stats.hasChanges)
        assertEquals(0, result.stats.modifiedCount)
        assertEquals(3, result.stats.addedCount)
        assertTrue(result.segments.any { it.kind == DiffKind.ADDED && it.text.contains("from TZ Notes") })
    }

    @Test
    fun diff_removedWordsMarkedAsRemoved() {
        val result = HistoryDiffEngine.diff("Keep this old word", "Keep this word")
        assertTrue(result.stats.hasChanges)
        assertEquals(1, result.stats.removedCount)
        assertTrue(result.segments.any { it.kind == DiffKind.REMOVED && it.text.contains("old") })
    }
}
