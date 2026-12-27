package com.tzerone.tznotes.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tzerone.tznotes.ui.theme.TzColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class EditorFieldState(text: String, cursor: Int) {
    var value by mutableStateOf(TextFieldValue(text, TextRange(cursor)))
    var isFocused by mutableStateOf(false)

    // Plain vars on purpose: layout and position change often and must not recompose anything.
    var layout: TextLayoutResult? = null
    var coordinates: LayoutCoordinates? = null

    val focusRequester = FocusRequester()
    val bringIntoView = BringIntoViewRequester()
    val doubleTap = SmartDoubleTap()

    /** Lightweight (length, hash) fingerprints of local edits not yet echoed back by ViewModel (zero extra String retention). */
    private val pendingEchoes = ArrayDeque<Long>()

    private fun fingerprint(text: String): Long =
        (text.length.toLong() shl 32) or (text.hashCode().toLong() and 0xFFFFFFFFL)

    /** Applies a local edit. Returns true when the text changed. */
    fun edit(next: TextFieldValue): Boolean {
        val changed = next.text != value.text
        if (changed) {
            pendingEchoes.addLast(fingerprint(next.text))
            if (pendingEchoes.size > 64) pendingEchoes.removeFirst()
        }
        value = next
        return changed
    }

    /** Applies ViewModel state, ignoring stale echoes of our own typing. */
    fun sync(text: String, selection: TextRange? = null, cursor: (TextFieldValue) -> TextRange): Boolean {
        if (text == value.text) {
            pendingEchoes.clear()
            if (selection == null || selection == value.selection) return false
            value = value.copy(selection = selection, composition = null)
            return true
        }
        if (selection == null) {
            val echo = pendingEchoes.indexOf(fingerprint(text))
            if (echo >= 0) {
                repeat(echo + 1) { pendingEchoes.removeFirst() }
                return false
            }
        }
        pendingEchoes.clear()
        value = TextFieldValue(text, selection ?: cursor(value))
        return true
    }

    fun collapse() {
        if (!value.selection.collapsed) {
            value = value.copy(selection = TextRange(value.selection.end))
        }
    }

    suspend fun reveal(offset: Int, topPx: Float, bottomPx: Float) {
        val result = layout ?: return
        if (coordinates?.isAttached != true) return
        val maxLen = result.layoutInput.text.length
        if (maxLen == 0) return
        val caret = result.getCursorRect(offset.coerceIn(0, maxLen))
        runCatching {
            bringIntoView.bringIntoView(
                Rect(caret.left, caret.top - topPx, caret.right, caret.bottom + bottomPx)
            )
        }
    }
}

/** Follows the caret while typing and the moving endpoint while a selection handle is dragged. */
@Composable
private fun KeepCaretVisible(field: EditorFieldState, readOnly: Boolean, imeVisible: Boolean) {
    val density = LocalDensity.current
    val latestReadOnly by rememberUpdatedState(readOnly)
    val topPx = with(density) { 24.dp.toPx() }
    val typingBottomPx = with(density) { 96.dp.toPx() }
    val dragBottomPx = with(density) { 48.dp.toPx() }

    LaunchedEffect(field, density) {
        var previous = field.value
        snapshotFlow { field.value }.collectLatest { current ->
            val old = previous
            previous = current
            if (!field.isFocused) return@collectLatest
            val sel = current.selection
            val isHandleDrag = !sel.collapsed &&
                !(sel.min == 0 && sel.max == current.text.length) &&
                (sel.start != old.selection.start || sel.end != old.selection.end)
            val target = when {
                sel.collapsed ->
                    if (!latestReadOnly && (current.text != old.text || sel != old.selection)) sel.end else null
                sel.min == 0 && sel.max == current.text.length -> null
                sel.start != old.selection.start && sel.end == old.selection.end -> sel.start
                sel.end != old.selection.end && sel.start == old.selection.start -> sel.end
                else -> null
            } ?: return@collectLatest
            // Avoid fighting smooth edge-scroll while a selection handle is being dragged rapidly.
            if (isHandleDrag) {
                delay(75L)
            } else {
                withFrameNanos { }
                withFrameNanos { }
            }
            field.reveal(target, topPx, if (sel.collapsed) typingBottomPx else dragBottomPx)
        }
    }

    LaunchedEffect(imeVisible) {
        if (imeVisible && field.isFocused && !latestReadOnly && field.value.selection.collapsed) {
            delay(220L) // let the keyboard finish resizing the viewport
            field.reveal(field.value.selection.end, topPx, typingBottomPx)
        }
    }
}

/**
 * The single text field used by the editor. Selection handles, magnifier and the
 * Copy/Cut/Paste menu are all Android's native ones.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditorTextField(
    field: EditorFieldState,
    placeholder: String,
    textStyle: TextStyle,
    readOnly: Boolean,
    imeVisible: Boolean,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = Dp.Unspecified,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onFocused: () -> Unit = {}
) {
    KeepCaretVisible(field, readOnly, imeVisible)

    Box(modifier = modifier.fillMaxWidth()) {
        if (field.value.text.isEmpty()) {
            Text(text = placeholder, style = textStyle, color = TzColors.TextFaint)
        }
        BasicTextField(
            value = field.value,
            onValueChange = { onValueChange(field.doubleTap.refine(field.value, it)) },
            readOnly = readOnly,
            textStyle = textStyle.copy(color = TzColors.Text),
            cursorBrush = SolidColor(if (readOnly) Color.Transparent else TzColors.AccentStrong),
            visualTransformation = visualTransformation,
            onTextLayout = { field.layout = it },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .then(field.doubleTap.modifier)
                .onGloballyPositioned { field.coordinates = it }
                .bringIntoViewRequester(field.bringIntoView)
                .focusRequester(field.focusRequester)
                .onFocusChanged {
                    val wasFocused = field.isFocused
                    field.isFocused = it.isFocused
                    if (it.isFocused) onFocused() else if (wasFocused) field.collapse()
                }
        )
    }
}
