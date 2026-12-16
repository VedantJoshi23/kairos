package io.github.vedantjoshi23.kairos.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

private val MaxBubbleWidth = 320.dp
private val ScreenMargin = 16.dp
private val ArrowHeight = 12.dp
private val RoomBelow = 24.dp
private val ArrowInset = 24.dp
private const val MAX_HEIGHT_SHARE = 0.45f

/** What the tooltip's buttons do. */
internal class TourActions(val onNext: () -> Unit, val onBack: () -> Unit, val onSkip: () -> Unit)

/** Where the tooltip sits: its top-left corner, whether it is above the control, and where its arrow points (from its left edge). */
internal data class BubblePlacement(val x: Float, val y: Float, val above: Boolean, val arrowX: Float)

/** The spacing rules of [placeBubble], in pixels. */
internal data class BubbleMetrics(val margin: Float, val roomBelow: Float, val arrow: Float, val arrowInset: Float)

/**
 * Below the [hole] when the room under it holds the bubble plus [BubbleMetrics.roomBelow], otherwise above.
 * Absolute coordinates; the bubble stays inside the margin of the screen and its arrow points at the
 * hole's centre, kept clear of the bubble's corners.
 */
internal fun placeBubble(hole: Rect, bubble: Size, screen: Size, m: BubbleMetrics): BubblePlacement {
    val x = (hole.center.x - bubble.width / 2f).coerceIn(m.margin, max(m.margin, screen.width - m.margin - bubble.width))
    val below = screen.height - hole.bottom >= bubble.height + m.roomBelow
    val y = if (below) hole.bottom + m.arrow / 3f else max(m.margin, hole.top - m.arrow / 3f - bubble.height)
    val arrowX = (hole.center.x - x).coerceIn(m.arrowInset, max(m.arrowInset, bubble.width - m.arrowInset))
    return BubblePlacement(x, y, !below, arrowX)
}

/** The tooltip: placed by [placeBubble], fading in with an 8 dp slide on every step. */
@Composable
internal fun TourBubble(step: TourStep, index: Int, count: Int, hole: Rect, screen: Size, actions: TourActions) {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val enter = remember(index) { Animatable(0f) }
    val enterMs = motionMs(200)
    LaunchedEffect(index) { enter.animateTo(1f, tween(enterMs)) }
    val width = minOf(MaxBubbleWidth, with(density) { screen.width.toDp() } - ScreenMargin * 2)
    val place = with(density) {
        val metrics = BubbleMetrics(ScreenMargin.toPx(), RoomBelow.toPx(), ArrowHeight.toPx(), ArrowInset.toPx())
        placeBubble(hole, Size(size.width.toFloat(), size.height.toFloat()), screen, metrics)
    }
    // Placement is in absolute screen coordinates, so it is laid out left-to-right and the
    // contents then follow the real layout direction (the arrow and the button row mirror).
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.offset { IntOffset(place.x.roundToInt(), place.y.roundToInt()) }
                .width(width)
                .onSizeChanged { size = it }
                .graphicsLayer {
                    alpha = if (size == IntSize.Zero) 0f else enter.value
                    translationY = (1f - enter.value) * 8.dp.toPx() * (if (place.above) -1f else 1f)
                }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                BubbleBody(step, index, count, place, density.run { (screen.height * MAX_HEIGHT_SHARE).toDp() }, actions)
            }
        }
    }
}

@Composable
private fun BubbleBody(step: TourStep, index: Int, count: Int, place: BubblePlacement, maxHeight: Dp, actions: TourActions) {
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.padding(top = if (place.above) 0.dp else ArrowHeight, bottom = if (place.above) ArrowHeight else 0.dp)) {
            Surface(
                color = fill,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.semantics {
                    paneTitle = "Step ${index + 1} of $count"
                    liveRegion = LiveRegionMode.Polite
                },
            ) {
                BubbleContent(step, index, count, maxHeight, actions)
            }
        }
        BubbleArrow(place, fill, Modifier.align(if (place.above) Alignment.BottomStart else Alignment.TopStart))
    }
}

@Composable
private fun BubbleArrow(place: BubblePlacement, color: Color, modifier: Modifier) {
    Canvas(modifier.fillMaxWidth().height(ArrowHeight).clearAndSetSemantics { }) {
        val h = size.height
        val path = Path().apply {
            val baseY = if (place.above) 0f else h
            val tipY = if (place.above) h else 0f
            moveTo(place.arrowX - h, baseY)
            lineTo(place.arrowX + h, baseY)
            lineTo(place.arrowX, tipY)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
private fun BubbleContent(step: TourStep, index: Int, count: Int, maxHeight: Dp, actions: TourActions) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(index) { runCatching { focus.requestFocus() } }
    val spoken = "Step ${index + 1} of $count. ${step.title}. ${step.body}"
    Column(
        Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.focusRequester(focus).focusable().clearAndSetSemantics {
                contentDescription = spoken
                heading()
            },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StepDots(index, count)
            Text(step.title, style = MaterialTheme.typography.titleSmall)
            Text(step.body, style = MaterialTheme.typography.bodyMedium)
        }
        TourButtons(isFirst = index == 0, isLast = index == count - 1, actions = actions)
    }
}

@Composable
private fun StepDots(index: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val color = if (i == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
        Text("${index + 1} of $count", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun TourButtons(isFirst: Boolean, isLast: Boolean, actions: TourActions) {
    val tall = Modifier.heightIn(min = 48.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = actions.onSkip, modifier = tall) { Text("Skip tour") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!isFirst) TextButton(onClick = actions.onBack, modifier = tall) { Text("Back") }
            Button(onClick = actions.onNext, modifier = tall) { Text(if (isLast) "Done" else "Next") }
        }
    }
}
