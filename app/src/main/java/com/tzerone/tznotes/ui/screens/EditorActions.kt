package com.tzerone.tznotes.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.FloatingButtonPosition
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors

private fun FloatingButtonPosition.toAlignment(): Alignment = when (this) {
    FloatingButtonPosition.BOTTOM_LEFT -> Alignment.BottomStart
    FloatingButtonPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
    FloatingButtonPosition.TOP_LEFT -> Alignment.TopStart
    FloatingButtonPosition.TOP_RIGHT -> Alignment.TopEnd
}

private val FloatingButtonPosition.isTop: Boolean
    get() = this == FloatingButtonPosition.TOP_LEFT || this == FloatingButtonPosition.TOP_RIGHT

@Composable
internal fun BoxScope.EditorFloatingActions(
    settings: AppSettings,
    imeVisible: Boolean,
    showEdit: Boolean,
    showPaste: Boolean,
    showCopy: Boolean,
    onEdit: () -> Unit,
    onPaste: () -> Unit,
    onCopy: () -> Unit
) {
    val editPosition = settings.fabEditPosition
    val actionsPosition = settings.fabActionsPosition
    val showGroup = showPaste || showCopy
    // Both button sets may be assigned to one corner: stack them instead of overlapping.
    val stackOffset = if (editPosition == actionsPosition && showGroup) 64.dp else 0.dp

    val editBase by animateDpAsState(
        targetValue = if (settings.wordCount) 56.dp else 22.dp,
        animationSpec = tween(200),
        label = "editFabBottom"
    )
    val actionsBottom by animateDpAsState(
        targetValue = when {
            imeVisible && settings.wordCount -> 48.dp
            imeVisible -> 14.dp
            settings.wordCount -> 56.dp
            else -> 22.dp
        },
        animationSpec = tween(200),
        label = "rightFabBottom"
    )

    AnimatedVisibility(
        visible = showEdit,
        enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { if (editPosition.isTop) -20 else 20 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { if (editPosition.isTop) -20 else 20 },
        modifier = Modifier
            .align(editPosition.toAlignment())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = if (editPosition.isTop) 76.dp + stackOffset else 0.dp,
                bottom = if (editPosition.isTop) 0.dp else editBase + stackOffset
            )
    ) {
        FloatingEditPill(onClick = onEdit)
    }

    AnimatedVisibility(
        visible = showGroup,
        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { if (actionsPosition.isTop) -22 else 22 },
        exit = fadeOut(tween(200)) + slideOutVertically(tween(220)) { if (actionsPosition.isTop) -22 else 22 },
        modifier = Modifier
            .align(actionsPosition.toAlignment())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = if (actionsPosition.isTop) 76.dp else 0.dp,
                bottom = if (actionsPosition.isTop) 0.dp else actionsBottom
            )
    ) {
        if (showPaste && !showCopy) {
            FloatingPastePill(onClick = onPaste)
        } else {
            Row(
                modifier = Modifier
                    .shadow(10.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(TzColors.BgElevated)
                    .border(1.dp, TzColors.CardBorder.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            if (showPaste) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(TzColors.Accent)
                        .clickable(onClick = onPaste),
                    contentAlignment = Alignment.Center
                ) {
                    TzIcons.PasteClipboard(
                        modifier = Modifier.size(19.dp),
                        tint = TzColors.OnAccent
                    )
                }
            }

            if (showCopy) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(TzColors.Accent)
                        .clickable(onClick = onCopy),
                    contentAlignment = Alignment.Center
                ) {
                    TzIcons.CopySquares(
                        modifier = Modifier.size(19.dp),
                        tint = TzColors.OnAccent
                    )
                }
            }
            }
        }
    }
}

@Composable
internal fun EditorWordCount(wordCount: Int, charCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .alpha(0.82f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        val wordText = if (wordCount == 1) "1 word" else "${wordCount} words"
        val charText = if (charCount == 1) "1 character" else "${charCount} characters"
        Text(
            text = wordText,
            color = TzColors.TextFaint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "·",
            color = TzColors.TextFaint.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
        Text(
            text = charText,
            color = TzColors.TextFaint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FloatingEditPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    UniformSingleActionFab(
        onClick = onClick,
        animationLabel = "editPillScale",
        modifier = modifier
    ) {
        TzIcons.EditPencil(
            modifier = Modifier.size(19.dp),
            tint = TzColors.OnAccent
        )
    }
}

@Composable
private fun FloatingPastePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    UniformSingleActionFab(
        onClick = onClick,
        animationLabel = "pastePillScale",
        modifier = modifier
    ) {
        TzIcons.PasteClipboard(
            modifier = Modifier.size(19.dp),
            tint = TzColors.OnAccent
        )
    }
}

@Composable
private fun UniformSingleActionFab(
    onClick: () -> Unit,
    animationLabel: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = animationLabel
    )
    // Restored subtle outer capsule outline framing a larger 48.dp inner accent circle.
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(TzColors.BgElevated)
            .border(1.dp, TzColors.CardBorder.copy(alpha = 0.7f), CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (pressed) TzColors.AccentStrong else TzColors.Accent)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}
