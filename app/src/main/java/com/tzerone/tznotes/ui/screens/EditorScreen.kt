package com.tzerone.tznotes.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.ui.state.EditorUiState
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors
import kotlinx.coroutines.delay

/** Local text state for one editor session. */
@Stable
internal class EditorFields(state: EditorUiState) {
    val title = state.title.take(Note.MAX_TITLE_LENGTH).let { EditorFieldState(it, it.length) }
    val body = EditorFieldState(state.body, 0)
    val codeTop = EditorFieldState(state.codeTop, state.codeTop.length)
    val codeMiddle = EditorFieldState(state.codeMiddle, 0)
    val codeBottom = EditorFieldState(state.codeBottom, state.codeBottom.length)
    val all = listOf(title, body, codeTop, codeMiddle, codeBottom)

    fun hasSelection(): Boolean = all.any { !it.value.selection.collapsed }

    fun collapseAllExcept(active: EditorFieldState) {
        all.forEach { if (it !== active) it.collapse() }
    }
}

@Composable
fun EditorScreen(
    viewModel: TzNotesViewModel,
    state: EditorUiState,
    activeNote: Note?,
    currentView: AppView,
    settings: AppSettings,
    menuOpen: Boolean,
    bodySelection: TextRange,
    onBodySelectionChange: (TextRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    // derivedStateOf: recompose when the keyboard shows/hides, not on every animation frame.
    val ime = WindowInsets.ime
    val imeVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }

    val fields = remember(state.sessionKey) { EditorFields(state) }
    val hasSelection by remember(fields) { derivedStateOf { fields.hasSelection() } }
    var focusedCodeZone by remember(state.sessionKey) { mutableIntStateOf(1) }
    var pendingFocus by remember(state.sessionKey) { mutableStateOf<EditorFieldState?>(null) }

    val scrollState = rememberScrollState()
    val viewport = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val selectionAutoScroll = rememberSelectionAutoScroll(scrollState) { fields.hasSelection() }

    val isPreviewMode = !state.isNew && !state.isEditing

    // ---- ViewModel -> field synchronisation
    LaunchedEffect(fields, state.title) {
        val text = state.title.take(Note.MAX_TITLE_LENGTH)
        fields.title.sync(text) { TextRange(it.selection.end.coerceIn(0, text.length)) }
    }

    LaunchedEffect(fields, state.codeTop, state.codeBottom, state.isCode) {
        if (!state.isCode) return@LaunchedEffect
        listOf(fields.codeTop to state.codeTop, fields.codeBottom to state.codeBottom).forEach { (field, text) ->
            field.sync(text) { old ->
                val delta = (text.length - old.text.length).coerceAtLeast(0)
                TextRange((old.selection.min + delta).coerceIn(0, text.length))
            }
        }
    }

    LaunchedEffect(fields, state.body, state.codeMiddle, state.activeSelection, state.isCode) {
        val field = if (state.isCode) fields.codeMiddle else fields.body
        val text = if (state.isCode) state.codeMiddle else state.body
        val target = state.activeSelection?.let {
            TextRange(it.start.coerceIn(0, text.length), it.end.coerceIn(0, text.length))
        }
        val applied = field.sync(text, target) {
            TextRange(it.selection.start.coerceIn(0, text.length), it.selection.end.coerceIn(0, text.length))
        }
        if (!applied) return@LaunchedEffect
        onBodySelectionChange(field.value.selection)
        if (target != null && !target.collapsed) {
            // Search match: focus it and scroll it into view.
            runCatching { field.focusRequester.requestFocus() }
            withFrameNanos { }
            withFrameNanos { }
            val margin = with(density) { 96.dp.toPx() }
            field.reveal(target.start, margin, margin)
        }
    }

    LaunchedEffect(state.sessionKey) {
        if (state.isOpen && state.isNew) {
            delay(60L)
            runCatching { fields.title.focusRequester.requestFocus() }
        }
    }

    // Focus only after the field has actually become editable, so the keyboard opens.
    LaunchedEffect(pendingFocus, state.isEditing) {
        val field = pendingFocus ?: return@LaunchedEffect
        if (!state.isEditing) return@LaunchedEffect
        withFrameNanos { }
        runCatching { field.focusRequester.requestFocus() }
        keyboard?.show()
        pendingFocus = null
    }

    // ---- Text styling (cached per text inside each transformation)
    val highlightBg = TzColors.Accent
    val highlightFg = TzColors.OnAccent
    val textColor = TzColors.Text
    val mutedColor = TzColors.TextMuted
    val codeSurface = TzColors.SubtleSurface
    val customAccent = !settings.accentColorHex.equals(AppSettings.DEFAULT_ACCENT_HEX, ignoreCase = true)
    val listNumberColor = if (customAccent) TzColors.AccentStrong else textColor

    val codeTransformation = remember(state.searchHighlights, highlightBg, highlightFg) {
        SearchHighlightTransformation(state.searchHighlights, highlightBg, highlightFg)
    }
    val bodyTransformation = remember(
        isPreviewMode, state.isCode, state.searchHighlights, highlightBg, highlightFg,
        textColor, mutedColor, listNumberColor, codeSurface
    ) {
        MarkdownPreviewTransformation(
            enabled = isPreviewMode && !state.isCode,
            normalTextColor = textColor,
            mutedTextColor = mutedColor,
            listNumberColor = listNumberColor,
            codeSurfaceColor = codeSurface,
            searchRanges = state.searchHighlights,
            highlightBg = highlightBg,
            highlightText = highlightFg
        )
    }

    // ---- Actions
    val clearSelections: () -> Unit = {
        focusManager.clearFocus(force = true)
        fields.all.forEach { it.collapse() }
        onBodySelectionChange(TextRange.Zero)
    }
    val latestClearSelections by rememberUpdatedState(clearSelections)

    /** First character visible at the top of the viewport, or null if the field starts on screen. */
    fun firstVisibleOffset(field: EditorFieldState): Int? {
        val layout = field.layout ?: return null
        val fieldCoords = field.coordinates?.takeIf { it.isAttached } ?: return null
        val viewportCoords = viewport[0]?.takeIf { it.isAttached } ?: return null
        val y = viewportCoords.positionInRoot().y - fieldCoords.positionInRoot().y
        if (y <= 0f) return null
        return layout.getOffsetForPosition(Offset(0f, y + 24f)).coerceIn(0, field.value.text.length)
    }

    val startEditing: () -> Unit = {
        viewModel.enterEditMode()
        val main = if (state.isCode) fields.codeMiddle else fields.body
        val offset = firstVisibleOffset(main)
        if (offset != null && (state.isCode || main.value.selection == TextRange.Zero)) {
            main.value = main.value.copy(selection = TextRange(offset))
            onBodySelectionChange(TextRange(offset))
        }
        val effectiveSectionId = state.sectionId.ifBlank { activeNote?.sectionId.orEmpty() }
        pendingFocus = when {
            !state.isCode -> fields.body
            offset != null || !showsCodePrefix(effectiveSectionId, settings, true) -> fields.codeMiddle
            else -> fields.codeTop
        }
    }

    val paste: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (text.isNotEmpty()) {
            val zone = if (state.isCode && state.isEditing) focusedCodeZone else 1
            val selection = when {
                !state.isCode -> fields.body.value.selection
                zone == 0 -> fields.codeTop.value.selection
                zone == 2 -> fields.codeBottom.value.selection
                else -> fields.codeMiddle.value.selection
            }
            viewModel.pasteIntoEditor(
                clipText = text,
                activeField = zone,
                selectionStart = selection.min,
                selectionEnd = selection.max
            )
        }
    }

    val copy: () -> Unit = {
        val text = if (state.isCode) {
            Note.combineCodeParts(state.codeTop, state.codeMiddle, state.codeBottom)
        } else {
            state.body
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val copied = runCatching {
            clipboard?.setPrimaryClip(ClipData.newPlainText("TZ Notes", text))
            clipboard != null
        }.getOrDefault(false)
        if (copied) viewModel.showToast("Copied to clipboard")
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TzColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            EditorTopBar(
                viewModel = viewModel,
                state = state,
                currentView = currentView,
                settings = settings,
                menuOpen = menuOpen,
                onAiFormat = { viewModel.formatEditorWithAi(focusedCodeZone) }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { viewport[0] = it }
                    .then(selectionAutoScroll)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .pointerInput(isPreviewMode) {
                            if (isPreviewMode) {
                                detectTapGestures(onTap = { latestClearSelections() })
                            }
                        }
                        .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 116.dp)
                ) {
                    EditorContent(
                        viewModel = viewModel,
                        state = state,
                        activeNote = activeNote,
                        settings = settings,
                        fields = fields,
                        isPreviewMode = isPreviewMode,
                        imeVisible = imeVisible,
                        bodyTransformation = bodyTransformation,
                        codeTransformation = codeTransformation,
                        onBodySelectionChange = onBodySelectionChange,
                        onCodeZoneFocused = { focusedCodeZone = it }
                    )
                }
            }

            if (settings.wordCount) {
                EditorWordCount(wordCount = state.wordCount, charCount = state.charCount)
            }
        }

        EditorFloatingActions(
            settings = settings,
            imeVisible = imeVisible,
            showEdit = isPreviewMode && settings.fabEdit && !hasSelection && !imeVisible,
            showPaste = settings.fabPaste && !hasSelection && (state.isNew || state.isEditing || state.isCode),
            showCopy = !state.isNew && settings.fabCopy && !hasSelection,
            onEdit = startEditing,
            onPaste = paste,
            onCopy = copy
        )
    }
}
