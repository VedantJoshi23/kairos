package io.github.vedantjoshi23.kairos.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** The 2.4 s loop of the long-press demo. */
private const val LOOP_MS = 2400
private const val PRESS_END = 0.10f
private const val RING_END = 0.35f // 0.25 of 2.4 s is the 600 ms fill
private const val DROP_END = 0.55f
private const val BOUNCE_END = 0.67f
private const val FADE_START = 0.90f

/** One frame of the demo, from the loop position. */
internal data class DemoFrame(
    val fingerAlpha: Float,
    val fingerScale: Float,
    val sweep: Float,
    val ringAlpha: Float,
    /** How far above its resting place the pin is, in units of 24 dp (negative: the bounce). */
    val pinLift: Float,
    val pinAlpha: Float,
)

/** The drawing with no motion: the finger down, the ring full, the pin in place (reduced motion). */
internal val StillDemoFrame = DemoFrame(0.9f, 0.85f, 360f, 1f, 0f, 1f)

private fun lerp01(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** The frame at loop position [t] (0..1): press, the ring fills, the finger lifts, the pin drops and bounces. */
internal fun demoFrame(t: Float): DemoFrame {
    val drop = lerp01(t, RING_END, DROP_END)
    val bounce = lerp01(t, DROP_END, BOUNCE_END)
    val lift = when {
        t < DROP_END -> (1f - drop) * (1f - drop)
        else -> -0.25f * sin(PI.toFloat() * bounce)
    }
    return DemoFrame(
        fingerAlpha = 0.9f * lerp01(t, 0f, 0.05f) * (1f - lerp01(t, RING_END, RING_END + 0.05f)),
        fingerScale = 1f - 0.15f * lerp01(t, 0f, PRESS_END),
        sweep = 360f * lerp01(t, PRESS_END, RING_END),
        ringAlpha = 1f - lerp01(t, RING_END, DROP_END),
        pinLift = lift,
        pinAlpha = lerp01(t, RING_END, RING_END + 0.05f) * (1f - lerp01(t, FADE_START, 1f)),
    )
}

/** The loop position, or a negative number under reduced motion (no infinite animation is created). */
@Composable
private fun rememberDemoClock(): State<Float> {
    if (LocalReducedMotion.current) return remember { mutableStateOf(-1f) }
    val transition = rememberInfiniteTransition(label = "tourDemo")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "tourDemoClock",
    )
}

/**
 * A drawing of the long-press (FEAT-GUIDED-TOUR step 2): a finger presses, a ring fills, a pin
 * drops. It creates no pin, stop or state. Hidden from accessibility: the tooltip says it all.
 */
@Composable
internal fun LongPressDemo(modifier: Modifier = Modifier) {
    val clock = rememberDemoClock()
    val frame = { clock.value.let { if (it < 0f) StillDemoFrame else demoFrame(it) } }
    Box(modifier.size(120.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val f = frame()
            val d = 64.dp.toPx()
            drawArc(
                color = Brand.TealLight.copy(alpha = f.ringAlpha),
                startAngle = -90f,
                sweepAngle = f.sweep,
                useCenter = false,
                topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f),
                size = Size(d, d),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Box(
            Modifier.size(36.dp)
                .graphicsLayer {
                    val f = frame()
                    alpha = f.fingerAlpha
                    scaleX = f.fingerScale
                    scaleY = f.fingerScale
                }
                .background(Color.White, CircleShape),
        )
        Icon(
            KairosIcons.LocationOn,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(40.dp).graphicsLayer {
                val f = frame()
                translationY = -20.dp.toPx() - f.pinLift * 24.dp.toPx()
                alpha = f.pinAlpha
            },
        )
    }
}
