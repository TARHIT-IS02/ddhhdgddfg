package com.tzerone.tznotes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.tzerone.tznotes.ui.screens.SmartListContinuation
import com.tzerone.tznotes.ui.screens.SmartTextSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartTextSelectorTest {

    @Test
    fun findDoubleTapSelection_selectsWholeWord() {
        val text = "Hello Compose world"
        val range = SmartTextSelector.findDoubleTapSelection(text, 8)
        assertEquals("Compose", text.substring(range.start, range.end))
    }

    @Test
    fun findDoubleTapSelection_selectsInsideMatchingDelimiters() {
        val text = "call(\"hello_world\")"
        val range = SmartTextSelector.findDoubleTapSelection(text, 9)
        assertEquals("hello_world", text.substring(range.start, range.end))
    }

    @Test
    fun findDoubleTapSelection_handlesEmptyTextSafely() {
        val range = SmartTextSelector.findDoubleTapSelection("", 0)
        assertEquals(0, range.start)
        assertEquals(0, range.end)
    }

    @Test
    fun smartListContinuation_generatesNextNumberAfterEnter() {
        val previous = TextFieldValue("1. hello", TextRange(8))
        val incoming = TextFieldValue("1. hello\n", TextRange(9))

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("1. hello\n2. ", result.text)
        assertEquals(TextRange(12), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_incrementsSequentialNumbers() {
        val previous = TextFieldValue("1. first\n2. second", TextRange(18))
        val incoming = TextFieldValue("1. first\n2. second\n", TextRange(19))

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("1. first\n2. second\n3. ", result.text)
        assertEquals(TextRange(22), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_preservesIndentation() {
        val previous = TextFieldValue("  1. sub", TextRange(8))
        val incoming = TextFieldValue("  1. sub\n", TextRange(9))

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("  1. sub\n  2. ", result.text)
        assertEquals(TextRange(14), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_handlesImeComposingCommitWithNewline() {
        val previous = TextFieldValue(
            text = "1. helo",
            selection = TextRange(7),
            composition = TextRange(3, 7)
        )
        val incoming = TextFieldValue(
            text = "1. hello\n",
            selection = TextRange(9),
            composition = null
        )

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("1. hello\n2. ", result.text)
        assertEquals(TextRange(12), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_handlesNonBreakingSpaceAfterDot() {
        val previous = TextFieldValue("1.\u00A0item", TextRange(7))
        val incoming = TextFieldValue("1.\u00A0item\n", TextRange(8))

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("1.\u00A0item\n2. ", result.text)
        assertEquals(TextRange(11), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_continuesNumberingOnEmptyNumberedLineEnter() {
        val previous = TextFieldValue("1. ", TextRange(3))
        val incoming = TextFieldValue("1. \n", TextRange(4))

        val result = SmartListContinuation.applyIfEnterInserted(previous, incoming)

        assertEquals("1. \n2. ", result.text)
        assertEquals(TextRange(7), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_continuesToExistingEmptyNextNumberWithoutDuplicating() {
        val previous = TextFieldValue("1. first\n2. second\n3. \n4. ", TextRange(18))
        val incoming = TextFieldValue("1. first\n2. second\n\n3. \n4. ", TextRange(19))

        val result = SmartListContinuation.applySmartEdit(previous, incoming)

        // Should NOT insert duplicate "3. " before existing "3. "
        assertEquals("1. first\n2. second\n\n3. \n4. ", result.text)
        assertEquals(TextRange(23), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_continuesToExistingNumberWithoutSpaceAndAddsSingleSpace() {
        val previous = TextFieldValue("1. a\n2. b\n3.\n4.", TextRange(9))
        val incoming = TextFieldValue("1. a\n2. b\n\n3.\n4.", TextRange(10))

        val result = SmartListContinuation.applySmartEdit(previous, incoming)

        assertEquals("1. a\n2. b\n\n3. \n4.", result.text)
        assertEquals(TextRange(14), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_continuesToExistingPopulatedNextNumberWithoutDuplicating() {
        val previous = TextFieldValue("1. a\n2. working\n3. existing third\n4. fourth", TextRange(15))
        val incoming = TextFieldValue("1. a\n2. working\n\n3. existing third\n4. fourth", TextRange(16))

        val result = SmartListContinuation.applySmartEdit(previous, incoming)

        assertEquals("1. a\n2. working\n\n3. existing third\n4. fourth", result.text)
        assertEquals(TextRange(34), result.selection)
        assertNull(result.composition)
    }

    @Test
    fun smartListContinuation_avoidsDoubleSpaceAfterExistingPrefix() {
        val previous = TextFieldValue("1. a\n2. b\n3. \n4. ", TextRange(13))
        val incoming = TextFieldValue("1. a\n2. b\n3.  \n4. ", TextRange(14))

        val result = SmartListContinuation.applySmartEdit(previous, incoming)

        assertEquals("1. a\n2. b\n3. \n4. ", result.text)
        assertEquals(TextRange(13), result.selection)
    }
}
