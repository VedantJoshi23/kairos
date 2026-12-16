package io.github.vedantjoshi23.kairos.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val HoleInflate = 8.dp
private val MaxCorner = 28.dp
private val CentreRadius = 48.dp

/** The cut-out in the scrim: its rectangle and corner radius, in pixels. */
internal data class Hole(val rect: Rect, val radius: Float)

/**
 * The hole for a control's [bounds], inflated and rounded, or a circle at the middle of the
 * screen when there is no control (the long-press step).
 */
internal fun holeFor(bounds: Rect?, screen: Size, density: Density): Hole {
    if (bounds == null) {
        val r = with(density) { CentreRadius.toPx() }
        return Hole(Rect(Offset(screen.width / 2f, screen.height / 2f), r), r)
    }
    val rect = bounds.inflate(with(density) { HoleInflate.toPx() })
    return Hole(rect, minOf(rect.height / 2f, with(density) { MaxCorner.toPx() }))
}

/**
 * The opt-in tour overlay (FEAT-GUIDED-TOUR): a dimmed screen with a spotlight cut around the
 * current step's control, a pulsing ring, and a tooltip. It consumes every touch, so nothing
 * underneath it (the map, the controls) can be used while it shows. [steps] are the steps this
 * run shows, already filtered to the controls that are laid out ([visibleTourSteps]).
 */
@Composable
fun Spotlight(
    steps: List<TourStep>,
    index: Int,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    targets: TourTargets,
    modifier: Modifier = Modifier,
) {
    if (steps.isEmpty()) return
    val at = index.coerceIn(0, steps.lastIndex)
    val step = steps[at]
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val hole = holeFor(step.key?.let { targets.bounds[it] }, screen, density)
        SpotlightScrim(hole, onNext)
        if (step.key == null) LongPressDemo(Modifier.align(Alignment.Center))
        TourBubble(step, at, steps.size, hole.rect, screen, TourActions(onNext, onBack, onSkip))
    }
}

@Composable
private fun SpotlightScrim(hole: Hole, onTap: () -> Unit) {
    val spec = tween<Rect>(motionMs(350), easing = Emphasized)
    val rect by animateValueAsState(hole.rect, Rect.VectorConverter, animationSpec = spec, label = "tourHole")
    val radius by animateFloatAsState(hole.radius, tween(motionMs(350), easing = Emphasized), label = "tourHoleRadius")
    val tap by rememberUpdatedState(onTap)
    val dark = isDarkSurface()
    val scrim = Color.Black.copy(alpha = if (dark) 0.7f else 0.6f)
    val ring = if (dark) Brand.TealLight else MaterialTheme.colorScheme.primary
    val pulse = rememberPulse()
    Canvas(
        Modifier.fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .pointerInput(Unit) { detectTapGestures { tap() } }
            .clearAndSetSemantics { },
    ) {
        drawRect(scrim)
        drawRoundRect(Color.Black, rect.topLeft, rect.size, CornerRadius(radius), blendMode = BlendMode.Clear)
        drawPulse(rect, radius, ring, pulse.value)
    }
}

/** 0..1 across each 1.2 s pulse. Under reduced motion there is no animation at all: a still ring at 0. */
@Composable
private fun rememberPulse(): State<Float> {
    if (LocalReducedMotion.current) return remember { mutableStateOf(0f) }
    val transition = rememberInfiniteTransition(label = "tourPulse")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "tourPulseValue",
    )
}

/** The ring grows 1.0 to 1.25 times as it fades from 0.6 to 0. */
private fun DrawScope.drawPulse(rect: Rect, radius: Float, color: Color, p: Float) {
    val scale = 1f + 0.25f * p
    val w = rect.width * scale
    val h = rect.height * scale
    val topLeft = Offset(rect.center.x - w / 2f, rect.center.y - h / 2f)
    drawRoundRect(
        color = color.copy(alpha = 0.6f * (1f - p)),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = CornerRadius(radius * scale),
        style = Stroke(width = 2.dp.toPx()),
    )
}
