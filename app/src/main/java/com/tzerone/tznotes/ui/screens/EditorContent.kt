package com.tzerone.tznotes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.SectionEditorMode
import com.tzerone.tznotes.ui.components.TzLabelBadge
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.EditorUiState
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
internal fun EditorContent(
    viewModel: TzNotesViewModel,
    state: EditorUiState,
    activeNote: Note?,
    settings: AppSettings,
    fields: EditorFields,
    isPreviewMode: Boolean,
    imeVisible: Boolean,
    bodyTransformation: VisualTransformation,
    codeTransformation: VisualTransformation,
    onBodySelectionChange: (TextRange) -> Unit,
    onCodeZoneFocused: (Int) -> Unit
) {
    val label = remember(activeNote?.label) { activeNote?.label?.normalized() }
    val readOnly = !state.isEditing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EditorTextField(
            field = fields.title,
            placeholder = "Title",
            textStyle = TzTypography.EditorTitle,
            readOnly = readOnly,
            imeVisible = imeVisible,
            onValueChange = { next ->
                val text = next.text.take(Note.MAX_TITLE_LENGTH)
                val clamped = if (text.length == next.text.length) next else next.copy(
                    text = text,
                    selection = TextRange(
                        next.selection.start.coerceIn(0, text.length),
                        next.selection.end.coerceIn(0, text.length)
                    )
                )
                if (fields.title.edit(clamped)) viewModel.onTitleChanged(clamped.text)
            },
            onFocused = { fields.collapseAllExcept(fields.title) },
            modifier = Modifier.weight(1f)
        )

        if (isPreviewMode || label != null) {
            // Bounded so a long label can never squeeze the title to zero width.
            Row(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .widthIn(max = 180.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isPreviewMode) ReadPreviewBadge()
                if (label != null) {
                    TzLabelBadge(
                        label = label,
                        minHeight = 24.dp,
                        fontSizeSp = 10f,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }

    HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
    Spacer(modifier = Modifier.height(16.dp))

    if (!state.isCode) {
        EditorTextField(
            field = fields.body,
            placeholder = "Note",
            textStyle = TzTypography.EditorBody,
            readOnly = readOnly,
            imeVisible = imeVisible,
            visualTransformation = bodyTransformation,
            minHeight = 340.dp,
            onValueChange = { next ->
                val edited = SmartListContinuation.applySmartEdit(fields.body.value, next)
                val changed = fields.body.edit(edited)
                onBodySelectionChange(edited.selection)
                if (changed) viewModel.onBodyChanged(edited.text)
            },
            onFocused = { fields.collapseAllExcept(fields.body) }
        )
        return
    }

    if (showsCodePrefix(state.sectionId.ifBlank { activeNote?.sectionId.orEmpty() }, settings, state.isCode)) {
        CodeSideZone(
            field = fields.codeTop,
            placeholder = "Header / prefix instructions...",
            readOnly = readOnly,
            imeVisible = imeVisible,
            onTextChanged = viewModel::onCodeTopChanged,
            onFocused = {
                onCodeZoneFocused(0)
                fields.collapseAllExcept(fields.codeTop)
            }
        )
        ZoneDivider()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TzColors.SubtleSurface)
            .border(1.dp, TzColors.SubtleBorder, RoundedCornerShape(12.dp))
    ) {
        EditorTextField(
            field = fields.codeMiddle,
            placeholder = "Tap to paste or edit middle snippet...",
            textStyle = TzTypography.CodeZoneBody,
            readOnly = false,
            imeVisible = imeVisible,
            visualTransformation = codeTransformation,
            minHeight = 110.dp,
            onValueChange = { next ->
                val changed = fields.codeMiddle.edit(next)
                onBodySelectionChange(next.selection)
                if (changed) viewModel.onCodeMiddleChanged(next.text)
            },
            onFocused = {
                onCodeZoneFocused(1)
                fields.collapseAllExcept(fields.codeMiddle)
            },
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 20.dp, end = 56.dp)
        )

        if (state.codeMiddle.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TzColors.DangerWash)
                    .border(1.dp, TzColors.Danger.copy(alpha = 0.35f), CircleShape)
                    .clickable {
                        fields.codeMiddle.edit(TextFieldValue("", TextRange.Zero))
                        onBodySelectionChange(TextRange.Zero)
                        viewModel.clearCodeMiddle()
                        runCatching { fields.codeMiddle.focusRequester.requestFocus() }
                    },
                contentAlignment = Alignment.Center
            ) {
                TzIcons.TrashBin(modifier = Modifier.size(18.dp), tint = TzColors.Danger)
            }
        }
    }

    ZoneDivider()

    CodeSideZone(
        field = fields.codeBottom,
        placeholder = "Footer / suffix instructions...",
        readOnly = readOnly,
        imeVisible = imeVisible,
        onTextChanged = viewModel::onCodeBottomChanged,
        onFocused = {
            onCodeZoneFocused(2)
            fields.collapseAllExcept(fields.codeBottom)
        }
    )
}

internal fun showsCodePrefix(sectionId: String, settings: AppSettings, isCode: Boolean): Boolean {
    val tabMode = sectionId.takeIf { it.isNotBlank() }
        ?.let { settings.findTab(it)?.editorMode }
    val mode = tabMode ?: if (isCode) SectionEditorMode.CODE else SectionEditorMode.NORMAL
    return mode != SectionEditorMode.TASKS
}

@Composable
private fun CodeSideZone(
    field: EditorFieldState,
    placeholder: String,
    readOnly: Boolean,
    imeVisible: Boolean,
    onTextChanged: (String) -> Unit,
    onFocused: () -> Unit
) {
    EditorTextField(
        field = field,
        placeholder = placeholder,
        textStyle = TzTypography.CodeZoneBody,
        readOnly = readOnly,
        imeVisible = imeVisible,
        minHeight = 76.dp,
        onValueChange = { next ->
            val edited = SmartListContinuation.applySmartEdit(field.value, next)
            if (field.edit(edited)) onTextChanged(edited.text)
        },
        onFocused = onFocused,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}

@Composable
private fun ZoneDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = TzColors.CardBorder,
        modifier = Modifier.padding(vertical = 12.dp)
    )
}

@Composable
private fun ReadPreviewBadge() {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(TzColors.SubtleSurface)
            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "READ PREVIEW",
            color = TzColors.TextMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}
