package com.tzerone.tznotes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.EditorUiState
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors

@Composable
internal fun EditorTopBar(
    viewModel: TzNotesViewModel,
    state: EditorUiState,
    currentView: AppView,
    settings: AppSettings,
    menuOpen: Boolean,
    onAiFormat: () -> Unit
) {
    val context = LocalContext.current
    val isTrash = currentView == AppView.TRASH || state.trashed
    val deleteLabel = if (isTrash) "Delete forever" else "Delete note"
    val archiveLabel = if (state.archived) "Unarchive note" else "Archive note"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        TzIconButton(onClick = { viewModel.closeEditor(save = true) }) {
            TzIcons.Back(modifier = Modifier.size(21.dp), tint = TzColors.Text)
        }

        Spacer(modifier = Modifier.weight(1f))

        TzIconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
            TzIcons.Undo(modifier = Modifier.size(20.dp), tint = TzColors.Text)
        }

        TzIconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
            TzIcons.Redo(modifier = Modifier.size(20.dp), tint = TzColors.Text)
        }

        TzIconButton(onClick = { viewModel.openSearchModal() }) {
            TzIcons.Search(modifier = Modifier.size(20.dp), tint = TzColors.Text)
        }

        if (settings.aiFormat) {
            TzIconButton(onClick = { onAiFormat() }) {
                TzIcons.Sparkles(modifier = Modifier.size(20.dp), tint = TzColors.Text)
            }
        }

        TzIconButton(onClick = { viewModel.toggleEditorPin() }) {
            TzIcons.Pin(
                modifier = Modifier.size(20.dp),
                tint = if (state.pinned) TzColors.Pin else TzColors.Text
            )
        }

        Box {
            TzIconButton(
                onClick = { viewModel.setEditorMenuOpen(!menuOpen) },
                isMenuOpen = menuOpen
            ) {
                TzIcons.MoreVert(modifier = Modifier.size(20.dp), tint = TzColors.Text)
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { viewModel.setEditorMenuOpen(false) },
                offset = DpOffset(0.dp, 6.dp),
                containerColor = TzColors.BgElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .widthIn(min = 172.dp)
                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                EditorMenuItem(label = "Label", onClick = { viewModel.openLabelFromEditor() }) { tint ->
                    TzIcons.LabelTag(modifier = Modifier.size(18.dp), tint = tint)
                }
                EditorMenuItem(label = "History", onClick = { viewModel.openHistoryFromEditor() }) { tint ->
                    TzIcons.HistoryClock(modifier = Modifier.size(18.dp), tint = tint)
                }
                EditorMenuItem(label = "Download", onClick = { viewModel.openDownloadFromEditor() }) { tint ->
                    TzIcons.DownloadTray(modifier = Modifier.size(18.dp), tint = tint)
                }
                EditorMenuItem(label = "Share", onClick = { viewModel.shareFromEditor(context) }) { tint ->
                    TzIcons.Share(modifier = Modifier.size(18.dp), tint = tint)
                }
                if (!isTrash) {
                    EditorMenuItem(label = archiveLabel, onClick = { viewModel.requestArchiveFromEditor() }) { tint ->
                        TzIcons.ArchiveBox(modifier = Modifier.size(18.dp), tint = tint)
                    }
                }
                EditorMenuItem(label = deleteLabel, isDanger = true, onClick = { viewModel.requestDeleteFromEditor() }) { tint ->
                    TzIcons.TrashBin(modifier = Modifier.size(18.dp), tint = tint)
                }
                EditorMenuItem(label = "Clear note", isDanger = true, onClick = { viewModel.requestClearNoteFromEditor() }) { tint ->
                    TzIcons.ClearNote(modifier = Modifier.size(18.dp), tint = tint)
                }
            }
        }
    }
}

@Composable
private fun EditorMenuItem(
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tint = if (isDanger) TzColors.Danger else if (pressed) TzColors.NavActiveTint else TzColors.Text

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) TzColors.NavHighlight else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        icon(tint)
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = if (isDanger) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}
