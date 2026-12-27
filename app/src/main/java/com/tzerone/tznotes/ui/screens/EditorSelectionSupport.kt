package com.tzerone.tznotes.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/**
 * Keeps the app's smart double-tap (e.g. select inside quotes/brackets) on top of the
 * native selection. It only observes touches and never consumes them.
 */
internal class SmartDoubleTap {
    private var lastDownMs = 0L
    private var lastX = 0f
    private var lastY = 0f
    private var armedUntilMs = 0L

    val modifier: Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val dx = down.position.x - lastX
            val dy = down.position.y - lastY
            val slop = viewConfiguration.touchSlop * 2.5f
            val isSecondTap = down.uptimeMillis - lastDownMs <= viewConfiguration.doubleTapTimeoutMillis &&
                dx * dx + dy * dy <= slop * slop
            armedUntilMs = if (isSecondTap) SystemClock.uptimeMillis() + 600L else 0L
            lastDownMs = down.uptimeMillis
            lastX = down.position.x
            lastY = down.position.y
        }
    }

    fun refine(current: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        if (incoming.text != current.text || incoming.selection.collapsed) return incoming
        if (incoming.selection == current.selection) return incoming
        if (SystemClock.uptimeMillis() > armedUntilMs) return incoming
        armedUntilMs = 0L
        val smart: TextRange = SmartTextSelector.findDoubleTapSelection(incoming.text, incoming.selection.min)
        return if (smart.collapsed) incoming else incoming.copy(selection = smart)
    }
}

/**
 * Continuous edge scrolling while the user long-presses and drags to extend a selection.
 * Returns a modifier for the scroll viewport. Nothing here triggers recomposition per frame.
 */
@Composable
internal fun rememberSelectionAutoScroll(
    scrollState: ScrollState,
    hasSelection: () -> Boolean
): Modifier {
    val density = LocalDensity.current
    val latestHasSelection by rememberUpdatedState(hasSelection)
    // Finger position as a fraction of the edge zone: -1..1, 0 = no scrolling.
    var pull by remember { mutableFloatStateOf(0f) }
    val active by remember { derivedStateOf { pull != 0f } }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val maxSpeed = with(density) { 720.dp.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            val p = pull
            if (!latestHasSelection() || p == 0f) {
                pull = 0f
                continue
            }
            scrollState.scrollBy(p * kotlin.math.abs(p) * maxSpeed * dt)
        }
    }

    return Modifier.pointerInput(Unit) {
        val zone = 72.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var scrolledAway = false
            var longPressed = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || event.changes.size > 1) break
                    val moved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                    val held = change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                    if (!longPressed) {
                        if (held && !scrolledAway) longPressed = true
                        else if (moved) scrolledAway = true
                    }
                    if (longPressed && moved) {
                        val edge = minOf(zone, size.height * 0.25f).coerceAtLeast(1f)
                        val y = change.position.y
                        pull = when {
                            y > size.height - edge -> ((y - (size.height - edge)) / edge).coerceAtMost(1f)
                            y < edge -> -((edge - y) / edge).coerceAtMost(1f)
                            else -> 0f
                        }
                    }
                }
            } finally {
                pull = 0f
            }
        }
    }
}
