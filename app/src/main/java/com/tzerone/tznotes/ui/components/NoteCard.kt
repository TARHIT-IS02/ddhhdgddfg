package com.tzerone.tznotes.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

private val NoteCardShape = RoundedCornerShape(18.dp)
private val FolderActionShape = RoundedCornerShape(8.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    forView: AppView,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onRestoreOrUnarchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val inFolder = forView.isFolder
    val showPin = note.pinned && forView != AppView.PINNED && !isSelectionMode
    val normalizedLabel = remember(note.label) { note.label?.normalized() }
    val previewBody = remember(note.isCode, note.codeTop, note.codeMiddle, note.codeBottom, note.body) {
        val raw = note.displayBody()
        if (raw.length > 700) raw.take(700) else raw
    }

    val bgColor = if (pressed) TzColors.CardHover else TzColors.Card
    val borderColor = when {
        isSelected -> TzColors.AccentStrong
        pressed -> TzColors.ModalBorder
        else -> TzColors.CardBorder
    }
    val borderWidth = if (isSelected) 2.dp else 1.dp

    // Avoid permanent graphicsLayer / spring animations per card so staggered-grid scrolling stays locked at 120fps.
    val cardModifier = modifier
        .then(
            if (isSelected) {
                Modifier.shadow(
                    elevation = 8.dp,
                    shape = NoteCardShape,
                    ambientColor = TzColors.AccentStrong.copy(alpha = 0.22f),
                    spotColor = TzColors.AccentStrong.copy(alpha = 0.22f)
                )
            } else {
                Modifier
            }
        )
        .clip(NoteCardShape)
        .background(bgColor)
        .border(borderWidth, borderColor, NoteCardShape)
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = if (!inFolder && onLongClick != null) {
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            } else null
        )

    Box(modifier = cardModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
        ) {
            if (note.title.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = note.title,
                        style = TzTypography.CardTitle,
                        color = TzColors.Text,
                        modifier = Modifier.weight(1f)
                    )
                    if (showPin || normalizedLabel != null) {
                        Row(
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .widthIn(max = 80.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showPin) {
                                TzIcons.Pin(
                                    modifier = Modifier.size(15.dp),
                                    tint = TzColors.Pin
                                )
                            }
                            if (normalizedLabel != null) {
                                TzLabelBadge(
                                    label = normalizedLabel,
                                    minHeight = 22.dp,
                                    fontSizeSp = 9.5f,
                                    horizontalPad = 7.dp
                                )
                            }
                        }
                    }
                }
            }

            val untitledBadges = note.title.isEmpty() && (showPin || normalizedLabel != null)
            if (previewBody.isNotEmpty() || note.title.isEmpty()) {
                // Untitled notes keep badges beside the preview, in layout, so they never overlap it.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = previewBody.ifEmpty { "Empty note" },
                        style = TzTypography.CardBody,
                        color = if (previewBody.isEmpty()) TzColors.TextFaint else TzColors.TextMuted,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (untitledBadges) {
                        Row(
                            modifier = Modifier.widthIn(max = 80.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showPin) {
                                TzIcons.Pin(modifier = Modifier.size(15.dp), tint = TzColors.Pin)
                            }
                            if (normalizedLabel != null) {
                                TzLabelBadge(
                                    label = normalizedLabel,
                                    minHeight = 22.dp,
                                    fontSizeSp = 9.5f,
                                    horizontalPad = 7.dp
                                )
                            }
                        }
                    }
                }
            }

            if (inFolder && (onRestoreOrUnarchive != null || onDelete != null)) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onRestoreOrUnarchive != null) {
                        FolderActionButton(
                            label = if (forView == AppView.ARCHIVE) "Unarchive" else "Restore",
                            isRestore = true,
                            onClick = onRestoreOrUnarchive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onDelete != null) {
                        FolderActionButton(
                            label = "Delete",
                            isRestore = false,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderActionButton(
    label: String,
    isRestore: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isRestore) TzColors.SuccessWash else TzColors.DangerWash
    val tint = if (isRestore) TzColors.Success else TzColors.Danger

    Row(
        modifier = modifier
            .clip(FolderActionShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isRestore) {
            TzIcons.RestoreArrow(modifier = Modifier.size(14.dp), tint = tint)
        } else {
            TzIcons.TrashBin(modifier = Modifier.size(14.dp), tint = tint)
        }
        Text(
            text = label,
            color = tint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.05.sp,
            maxLines = 1
        )
    }
}
