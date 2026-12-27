package com.tzerone.tznotes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.local.LocalStorage
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.domain.DiffKind
import com.tzerone.tznotes.domain.DiffResult
import com.tzerone.tznotes.domain.HistoryDiffEngine
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HistoryBoxShape = RoundedCornerShape(18.dp)
private val HistoryActionShape = RoundedCornerShape(8.dp)
private val HistoryBottomButtonShape = RoundedCornerShape(12.dp)

@Composable
fun HistoryScreen(
    isOpen: Boolean,
    noteTitle: String,
    currentSnapshot: HistorySnapshot,
    entries: List<HistorySnapshot>,
    selectedPreview: HistorySnapshot?,
    onSelectPreview: (HistorySnapshot) -> Unit,
    onClosePreview: () -> Unit,
    onRestore: (HistorySnapshot) -> Unit,
    onBack: () -> Unit
) {
    if (!isOpen) return

    if (selectedPreview != null) {
        HistoryPreviewScreen(
            snapshot = selectedPreview,
            currentSnapshot = currentSnapshot,
            onRestore = { onRestore(selectedPreview) },
            onBack = onClosePreview
        )
        return
    }

    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.Bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Dedicated Page Top Bar (matches Home / Editor layout)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TzIconButton(onClick = onBack, size = 40.dp) {
                TzIcons.Back(modifier = Modifier.size(22.dp), tint = TzColors.Text)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recovery History",
                    style = TzTypography.ModalTitle,
                    color = TzColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val countText = "${entries.size}/${LocalStorage.MAX_HISTORY_ENTRIES} saved versions"
                val subtitle = if (noteTitle.isNotBlank()) "$noteTitle · $countText" else countText
                Text(
                    text = subtitle,
                    color = TzColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(HistoryBoxShape)
                        .background(TzColors.Card)
                        .border(1.dp, TzColors.CardBorder, HistoryBoxShape)
                        .padding(horizontal = 20.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TzIcons.HistoryClock(
                        modifier = Modifier.size(34.dp),
                        tint = TzColors.TextFaint
                    )
                    Text(
                        text = "No recovery versions yet",
                        style = TzTypography.CardTitle,
                        color = TzColors.Text,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Up to ${LocalStorage.MAX_HISTORY_ENTRIES} previous versions are saved automatically whenever you edit, save, format, or clear this note.",
                        color = TzColors.TextMuted,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(
                    items = entries,
                    key = { index, item -> "${item.sessionId}_${item.ts}_$index" }
                ) { index, entry ->
                    HistorySectionCard(
                        entry = entry,
                        versionNumber = entries.size - index,
                        timestampText = formatter.format(Date(entry.ts)),
                        onPreview = { onSelectPreview(entry) },
                        onRestore = { onRestore(entry) }
                    )
                }
            }
        }
    }
}

/**
 * Boxy section-based card matching the Home screen NoteCard design.
 * Clicking the card opens the dedicated full-page preview; the action bar lets users restore directly.
 */
@Composable
private fun HistorySectionCard(
    entry: HistorySnapshot,
    versionNumber: Int,
    timestampText: String,
    onPreview: () -> Unit,
    onRestore: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val previewBody = remember(entry) {
        entry.previewText().ifBlank { "Empty content" }
    }
    val wordTotal = remember(entry) { entry.wordCount() }
    val milestoneLabel = remember(entry.milestone, wordTotal) {
        val base = entry.milestone.ifBlank { "Saved version" }
        val words = if (wordTotal == 1) "1 word" else "$wordTotal words"
        "$base · $words"
    }
    val hasTitle = entry.title.isNotBlank()
    val bgColor = if (pressed) TzColors.CardHover else TzColors.Card
    val borderColor = if (pressed) TzColors.ModalBorder else TzColors.CardBorder

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HistoryBoxShape)
            .background(bgColor)
            .border(1.dp, borderColor, HistoryBoxShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPreview
            )
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
    ) {
        // Metadata header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TzColors.AccentWash)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "v$versionNumber",
                        color = TzColors.AccentStrong,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = timestampText,
                    color = TzColors.Text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = milestoneLabel,
                color = TzColors.TextFaint,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Note Title (matches NoteCard)
        if (hasTitle) {
            Text(
                text = entry.title.trim(),
                style = TzTypography.CardTitle,
                color = TzColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }

        // Note Body preview (matches NoteCard boxy layout)
        Text(
            text = previewBody,
            style = TzTypography.CardBody,
            color = if (entry.previewText().isBlank()) TzColors.TextFaint else TzColors.TextMuted,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
        Spacer(modifier = Modifier.height(8.dp))

        // Action row (Preview hint + direct Restore matching NoteCard FolderActionButton)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(HistoryActionShape)
                    .background(TzColors.SubtleSurface)
                    .border(1.dp, TzColors.SubtleBorder, HistoryActionShape)
                    .clickable(onClick = onPreview)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TzIcons.DocumentFile(modifier = Modifier.size(14.dp), tint = TzColors.TextMuted)
                Text(
                    text = "Preview",
                    color = TzColors.Text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(HistoryActionShape)
                    .background(TzColors.SuccessWash)
                    .clickable(onClick = onRestore)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TzIcons.RestoreArrow(modifier = Modifier.size(14.dp), tint = TzColors.Success)
                Text(
                    text = "Restore",
                    color = TzColors.Success,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Full-screen note-like Preview page for a selected recovery snapshot.
 * Includes:
 * - Dedicated "View Changes" toggle button comparing this snapshot against the current note:
 *   - Changed/modified words highlighted using the app's active color theme
 *   - Newly added words/characters rendered faded/muted alongside normal text
 * - Dedicated bottom "Restore" button
 */
@Composable
fun HistoryPreviewScreen(
    snapshot: HistorySnapshot,
    currentSnapshot: HistorySnapshot,
    onRestore: () -> Unit,
    onBack: () -> Unit
) {
    var showChanges by remember(snapshot.sessionId, snapshot.ts) { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }
    val timestampText = remember(snapshot.ts) { formatter.format(Date(snapshot.ts)) }
    val wordTotal = remember(snapshot) { snapshot.wordCount() }

    val oldFullBody = remember(snapshot) {
        if (snapshot.isCode) {
            Note.combineCodeParts(snapshot.codeTop, snapshot.codeMiddle, snapshot.codeBottom)
        } else {
            snapshot.body
        }
    }
    val newFullBody = remember(currentSnapshot) {
        if (currentSnapshot.isCode) {
            Note.combineCodeParts(
                currentSnapshot.codeTop,
                currentSnapshot.codeMiddle,
                currentSnapshot.codeBottom
            )
        } else {
            currentSnapshot.body
        }
    }

    val titleDiff = remember(snapshot.title, currentSnapshot.title) {
        HistoryDiffEngine.diff(snapshot.title, currentSnapshot.title)
    }
    val bodyDiff = remember(oldFullBody, newFullBody) {
        HistoryDiffEngine.diff(oldFullBody, newFullBody)
    }

    val totalModified = titleDiff.stats.modifiedCount + bodyDiff.stats.modifiedCount
    val totalAdded = titleDiff.stats.addedCount + bodyDiff.stats.addedCount
    val totalRemoved = titleDiff.stats.removedCount + bodyDiff.stats.removedCount
    val hasAnyChanges = titleDiff.stats.hasChanges || bodyDiff.stats.hasChanges

    val textColor = TzColors.Text
    val accentWash = TzColors.AccentWash
    val accentStrong = TzColors.AccentStrong
    val danger = TzColors.Danger
    val dangerWash = TzColors.DangerWash

    val diffTitleAnnotated = remember(titleDiff, textColor, accentWash, accentStrong, danger, dangerWash) {
        buildDiffAnnotatedString(titleDiff, textColor, accentWash, accentStrong, danger, dangerWash)
    }
    val diffBodyAnnotated = remember(bodyDiff, textColor, accentWash, accentStrong, danger, dangerWash) {
        buildDiffAnnotatedString(bodyDiff, textColor, accentWash, accentStrong, danger, dangerWash)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.Bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TzIconButton(onClick = onBack, size = 40.dp) {
                TzIcons.Back(modifier = Modifier.size(22.dp), tint = TzColors.Text)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showChanges) "View Changes" else "Version Preview",
                    style = TzTypography.ModalTitle,
                    color = TzColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaText = "${snapshot.milestone.ifBlank { "Saved" }} · $timestampText · ${if (wordTotal == 1) "1 word" else "$wordTotal words"}"
                Text(
                    text = metaText,
                    color = TzColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

        // Legend bar when Diff View is active
        if (showChanges) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TzColors.BgElevated)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DiffLegendChip(
                    label = "Changed ($totalModified)",
                    bg = TzColors.AccentWash,
                    fg = TzColors.AccentStrong,
                    isBold = true
                )
                DiffLegendChip(
                    label = "Added ($totalAdded)",
                    bg = TzColors.SubtleSurface,
                    fg = TzColors.Text.copy(alpha = 0.48f),
                    isBold = false
                )
                if (totalRemoved > 0) {
                    DiffLegendChip(
                        label = "Removed ($totalRemoved)",
                        bg = TzColors.DangerWash,
                        fg = TzColors.Danger,
                        isBold = false,
                        strikethrough = true
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)
        }

        // Scrollable full-page note preview / diff view
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showChanges && !hasAnyChanges) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(HistoryBoxShape)
                        .background(TzColors.Card)
                        .border(1.dp, TzColors.CardBorder, HistoryBoxShape)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "This version matches the current note exactly.",
                        color = TzColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Boxy Note Container matching app design language
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HistoryBoxShape)
                    .background(TzColors.Card)
                    .border(1.dp, TzColors.CardBorder, HistoryBoxShape)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title section
                if (showChanges) {
                    if (snapshot.title.isNotBlank() || currentSnapshot.title.isNotBlank()) {
                        Text(
                            text = diffTitleAnnotated,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 27.sp,
                            color = TzColors.Text
                        )
                    } else {
                        Text(
                            text = "Untitled note",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TzColors.TextFaint
                        )
                    }
                } else {
                    Text(
                        text = snapshot.title.ifBlank { "Untitled note" },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 27.sp,
                        color = if (snapshot.title.isNotBlank()) TzColors.Text else TzColors.TextFaint
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)

                // Body section
                if (showChanges) {
                    if (oldFullBody.isBlank() && newFullBody.isBlank()) {
                        Text(
                            text = "No body text",
                            style = TzTypography.CardBody,
                            color = TzColors.TextFaint
                        )
                    } else {
                        Text(
                            text = diffBodyAnnotated,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            color = TzColors.Text
                        )
                    }
                } else if (snapshot.isCode) {
                    CodePreviewSection("Top", snapshot.codeTop)
                    CodePreviewSection("Main", snapshot.codeMiddle)
                    CodePreviewSection("Bottom", snapshot.codeBottom)
                } else {
                    Text(
                        text = snapshot.body.ifBlank { "Empty note content" },
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = if (snapshot.body.isNotBlank()) TzColors.Text else TzColors.TextFaint
                    )
                }
            }
        }

        // Dedicated Bottom Action Bar
        HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TzColors.BgElevated)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // View Changes toggle button
            val changesBg = if (showChanges) TzColors.AccentWash else TzColors.Card
            val changesBorder = if (showChanges) TzColors.AccentStrong else TzColors.CardBorder
            val changesTint = if (showChanges) TzColors.AccentStrong else TzColors.Text

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(HistoryBottomButtonShape)
                    .background(changesBg)
                    .border(1.dp, changesBorder, HistoryBottomButtonShape)
                    .clickable { showChanges = !showChanges },
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TzIcons.Sparkles(modifier = Modifier.size(16.dp), tint = changesTint)
                Text(
                    text = if (showChanges) "Hide Changes" else "View Changes",
                    color = changesTint,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            // Dedicated Restore button
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(HistoryBottomButtonShape)
                    .background(TzColors.Success)
                    .clickable(onClick = onRestore),
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TzIcons.RestoreArrow(modifier = Modifier.size(16.dp), tint = TzColors.Bg)
                Text(
                    text = "Restore",
                    color = TzColors.Bg,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CodePreviewSection(label: String, text: String) {
    if (text.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label.uppercase(Locale.getDefault()),
            color = TzColors.TextFaint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(TzColors.InputBg)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = TzColors.Text
            )
        }
    }
}

@Composable
private fun DiffLegendChip(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    isBold: Boolean,
    strikethrough: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Medium,
            textDecoration = if (strikethrough) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 1
        )
    }
}

private fun buildDiffAnnotatedString(
    diffResult: DiffResult,
    baseTextColor: androidx.compose.ui.graphics.Color,
    accentWash: androidx.compose.ui.graphics.Color,
    accentStrong: androidx.compose.ui.graphics.Color,
    dangerColor: androidx.compose.ui.graphics.Color,
    dangerWash: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    for (segment in diffResult.segments) {
        val style = when (segment.kind) {
            DiffKind.UNCHANGED -> SpanStyle(color = baseTextColor)
            DiffKind.MODIFIED -> SpanStyle(
                color = accentStrong,
                background = accentWash,
                fontWeight = FontWeight.SemiBold
            )
            DiffKind.ADDED -> SpanStyle(
                color = baseTextColor.copy(alpha = 0.45f)
            )
            DiffKind.REMOVED -> SpanStyle(
                color = dangerColor.copy(alpha = 0.85f),
                background = dangerWash,
                textDecoration = TextDecoration.LineThrough
            )
        }
        pushStyle(style)
        append(segment.text)
        pop()
    }
}
