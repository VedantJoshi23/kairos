package io.github.vedantjoshi23.kairos.feature.map.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta

/** Display names. Working names until the owner chooses public ones (ADR-0001 rule 4): rename here only. */
object SkinNames {
    private val names = mapOf(
        "terrain-sepia" to "Terrain Sepia",
        "vertical-night" to "Vertical Night",
        "cube-3d" to "Cube 3D",
        "tactical-grid" to "Tactical Grid",
    )
    private val order = listOf("terrain-sepia", "vertical-night", "cube-3d", "tactical-grid")

    fun of(id: String): String = names[id] ?: id.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    /** Catalogue order (DISC-FEATURE-INVENTORY C2); unknown skins follow, alphabetically. */
    fun sorted(skins: List<SkinMeta>): List<SkinMeta> =
        skins.sortedWith(compareBy<SkinMeta> { order.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }.thenBy { it.id })
}

/** The "3D" badge, never a " · 3D" suffix. */
@Composable
fun ThreeDBadge(modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text("3D", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/**
 * Two-column grid of skin cards (UX-BRIEF §3.3). Swatches are abstract Compose drawings from
 * the skin accents, never map renders, so they carry no boundary or attribution risk (Law 12).
 */
@Composable
fun SkinPickerGrid(skins: List<SkinMeta>, selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkinNames.sorted(skins).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { skin -> SkinCard(skin, skin.id == selectedId, { onSelect(skin.id) }, Modifier.weight(1f)) }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SkinCard(skin: SkinMeta, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val name = SkinNames.of(skin.id)
    val description = "$name, ${if (skin.is3D) "3D" else "flat"} map style"
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            // Stated explicitly as well, so TalkBack and UI tests both see which style is active.
            .semantics(mergeDescendants = true) {
                contentDescription = description
                this.selected = selected
                stateDescription = if (selected) "Selected" else "Not selected"
            }
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
        ) {
            Box {
                Canvas(Modifier.fillMaxSize()) { drawSwatch(skin) }
                if (skin.is3D) ThreeDBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
                if (selected) {
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                        Icon(KairosIcons.CheckCircleFilled, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun hex(s: String): Color = Color(android.graphics.Color.parseColor(s))

private fun DrawScope.drawSwatch(skin: SkinMeta) {
    val w = size.width
    val h = size.height
    when (skin.id) {
        "terrain-sepia" -> {
            drawRect(hex("#E9DCC0"))
            drawOval(hex("#1F3A4D"), topLeft = Offset(-0.15f * w, 0.55f * h), size = Size(0.5f * w, 0.6f * h))
            val road = hex("#7A5C3A")
            listOf(2f to 0.25f, 1.5f to 0.5f, 1f to 0.75f).forEach { (width, y) ->
                val p = Path().apply {
                    moveTo(0f, y * h)
                    cubicTo(0.3f * w, (y - 0.2f) * h, 0.6f * w, (y + 0.15f) * h, w, (y - 0.1f) * h)
                }
                drawPath(p, road, style = Stroke(width.dp.toPx()))
            }
        }
        "vertical-night" -> {
            drawRect(hex("#0B1020"))
            val cyan = hex("#22E3F2")
            listOf(0.12f to 0.55f, 0.32f to 0.35f, 0.5f to 0.5f, 0.66f to 0.25f, 0.8f to 0.45f).forEach { (x, top) ->
                isoBox(x * w, top * h, 0.12f * w, (0.85f - top) * h, cyan, null)
            }
            val road = Path().apply {
                moveTo(0f, 0.9f * h)
                lineTo(w, 0.7f * h)
            }
            drawPath(road, hex("#FF3EA5"), style = Stroke(2.dp.toPx()))
        }
        "cube-3d" -> {
            drawRect(hex("#7CB342"))
            drawRect(hex("#3F76E4"), topLeft = Offset(0f, 0.82f * h), size = Size(w, 0.18f * h))
            listOf(0.15f to 0.45f, 0.4f to 0.3f, 0.62f to 0.5f, 0.8f to 0.35f).forEach { (x, top) ->
                isoBox(x * w, top * h, 0.14f * w, 0.22f * h, hex("#5D8C2B"), hex("#8BC34A"))
            }
        }
        "tactical-grid" -> {
            drawRect(hex("#C8C2A3"))
            val line = hex("#3B3B30").copy(alpha = 0.2f)
            val step = 12.dp.toPx()
            var x = step
            while (x < w) {
                drawLine(line, Offset(x, 0f), Offset(x, h), 1f)
                x += step
            }
            var y = step
            while (y < h) {
                drawLine(line, Offset(0f, y), Offset(w, y), 1f)
                y += step
            }
            val road = Path().apply {
                moveTo(0f, 0.7f * h)
                cubicTo(0.35f * w, 0.4f * h, 0.65f * w, 0.8f * h, w, 0.35f * h)
            }
            drawPath(road, hex("#C2A23A"), style = Stroke(2.dp.toPx()))
        }
        else -> drawRect(hex(skin.land))
    }
}

/** An isometric box: outlined only when [top] is null, otherwise filled with a lighter top face. */
private fun DrawScope.isoBox(x: Float, y: Float, width: Float, height: Float, side: Color, top: Color?) {
    val d = width * 0.35f
    val front = Path().apply {
        moveTo(x, y + d)
        lineTo(x + width, y + d)
        lineTo(x + width, y + d + height)
        lineTo(x, y + d + height)
        close()
    }
    val lid = Path().apply {
        moveTo(x, y + d)
        lineTo(x + d, y)
        lineTo(x + width + d, y)
        lineTo(x + width, y + d)
        close()
    }
    val right = Path().apply {
        moveTo(x + width, y + d)
        lineTo(x + width + d, y)
        lineTo(x + width + d, y + height)
        lineTo(x + width, y + d + height)
        close()
    }
    if (top == null) {
        listOf(front, lid, right).forEach { drawPath(it, side, style = Stroke(1.dp.toPx())) }
    } else {
        drawPath(front, side)
        drawPath(right, side.copy(alpha = 0.8f))
        drawPath(lid, top)
    }
}
