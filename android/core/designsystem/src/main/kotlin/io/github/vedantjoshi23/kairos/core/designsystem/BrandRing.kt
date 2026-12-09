package io.github.vedantjoshi23.kairos.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The "moment ring" mark (UX-BRIEF §2.1): a 300° amber ring around the destination dot, with
 * the teal traveller in the 60° gap at the upper right. Same geometry as the launcher icon.
 */
@Composable
fun BrandRing(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val unit = this.size.minDimension / 60f // the icon art spans 60 of its 108 units
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val r = 24f * unit
        // Gap centred at 45° above the x axis: Compose angles run clockwise from 3 o'clock.
        drawArc(
            color = Brand.Amber,
            startAngle = -15f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(2 * r, 2 * r),
            style = Stroke(width = 6f * unit, cap = StrokeCap.Round),
        )
        drawCircle(Brand.Amber, radius = 7f * unit, center = c)
        val a = Math.toRadians(-45.0)
        drawCircle(Brand.TealLight, radius = 5f * unit, center = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat()))
    }
}
