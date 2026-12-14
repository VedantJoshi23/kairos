package io.github.vedantjoshi23.kairos.feature.map.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.KairosMap
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import kotlin.math.abs

/** The locate-me button's state (UX-BRIEF §3.2). */
enum class LocateState { IDLE, SEARCHING, FOLLOWING, DENIED }

private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

/**
 * Home map (UX-BRIEF §3.2): full-bleed map, a top row with the skin pill and Settings, a right
 * rail with 2D/3D and locate-me in the thumb zone, and one bottom-slot occupant chosen by app/.
 * The skin picker takes the slot while it is open. app/ supplies [modeButton], the 48 dp travel
 * mode button that follows the skin pill (FEAT-COMMUTE-MODE §3 amends the top row), and
 * [searchButton], the 48 dp place-search button beside Settings (FEAT-PLACE-SEARCH, slice 3).
 * [onCameraIdle] reports the viewport centre once the camera settles: the search bias.
 */
@Composable
fun MapScreen(
    onMapError: (Throwable) -> Unit,
    styleJson: String,
    overlays: List<Overlay>,
    camera: CameraRequest?,
    onCameraRequest: (CameraRequest) -> Unit,
    onLongPress: (Double, Double) -> Unit,
    onUserPan: () -> Unit,
    locate: LocateState,
    onLocateMe: () -> Unit,
    skins: List<SkinMeta>,
    selectedSkin: String,
    onSelectSkin: (String) -> Unit,
    flat: Boolean,
    onFlatChange: (Boolean) -> Unit,
    showGrid: Boolean,
    onOpenSettings: () -> Unit,
    onShowCredits: () -> Unit,
    slotKey: Any?,
    bottomSlot: @Composable () -> Unit,
    aboveSlot: @Composable () -> Unit = {},
    modeButton: (@Composable () -> Unit)? = null,
    searchButton: (@Composable () -> Unit)? = null,
    onCameraIdle: (lat: Double, lon: Double) -> Unit = { _, _ -> },
) {
    val selected = skins.firstOrNull { it.id == selectedSkin }
    val tilted = selected?.is3D == true && !flat
    val density = LocalDensity.current
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    var pickerOpen by remember { mutableStateOf(false) }
    var bearing by remember { mutableFloatStateOf(0f) }
    var bottomTopPx by remember { mutableFloatStateOf(screenPx) }
    var rootHeightPx by remember { mutableIntStateOf(0) }
    var creditBottomPx by remember { mutableFloatStateOf(screenPx) }
    val reduced = LocalReducedMotion.current
    // A new occupant (a dropped pin, a started trip) takes the slot back from the picker.
    LaunchedEffect(slotKey) { pickerOpen = false }
    BackHandler(enabled = pickerOpen) { pickerOpen = false }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootHeightPx = it.size.height }) {
        val height = if (rootHeightPx > 0) rootHeightPx.toFloat() else screenPx
        KairosMap(
            styleJson = styleJson,
            overlays = overlays,
            showGrid = showGrid,
            tilted = tilted,
            camera = camera,
            animate = !reduced,
            topPaddingDp = 72,
            bottomPaddingPx = (height - bottomTopPx).toInt().coerceAtLeast(0),
            // Centres the "i" on the 28 dp pill. 13 dp, measured on device: the 21 dp icon plus
            // MapLibre's own padding below it (EVD-057).
            attributionBottomPx = (height - creditBottomPx + with(density) { 13.dp.toPx() }).toInt().coerceAtLeast(0),
            // The "i" sits on the map itself, so it follows the skin's brightness, not the app theme.
            attributionTint = if (selected?.isLight != false) 0xFF0E1A24.toInt() else 0xFFFFFFFF.toInt(),
            onLongPress = onLongPress,
            onBearingChange = { bearing = it },
            onUserPan = onUserPan,
            onError = onMapError,
            modifier = Modifier.fillMaxSize(),
            onCameraIdle = onCameraIdle,
        )

        // Top row: skin pill · 8 dp · mode button · flexible gap · Settings (FEAT-COMMUTE-MODE §3).
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // With the mode button the pill may use screen width − 144 dp (16 + 8 + 48 + 8 + 48 + 16),
                // and 56 dp less with the search button (48 + 8).
                val screenW = LocalConfiguration.current.screenWidthDp
                val searchW = if (searchButton != null) 56 else 0
                val pillMax = if (modeButton != null) (screenW - 144 - searchW).coerceAtLeast(120) else (screenW * 0.6f).toInt()
                SkinPill(skins, selected, onOpen = { pickerOpen = !pickerOpen }, onSelectSkin = onSelectSkin, tilted = tilted, maxWidthDp = pillMax)
                if (modeButton != null) {
                    Spacer(Modifier.width(8.dp))
                    modeButton()
                }
                Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
                if (searchButton != null) {
                    searchButton()
                    Spacer(Modifier.width(8.dp))
                }
                RoundButton(KairosIcons.Settings, "Settings", onOpenSettings)
            }
            AnimatedVisibility(
                visible = abs(bearing) > 0.5f,
                enter = fadeIn(tween(motionMs(150))),
                exit = fadeOut(tween(motionMs(150))),
                modifier = Modifier.align(Alignment.End),
            ) {
                ChromeSurface(onClick = { onCameraRequest(CameraRequest.North()) }, modifier = Modifier.size(48.dp).semantics { contentDescription = "Reset map to north" }) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(KairosIcons.Navigation, null, modifier = Modifier.size(22.dp).rotate(-bearing), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // Bottom: credits and the right rail, then extra chips, then the one slot occupant.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .onGloballyPositioned { bottomTopPx = it.positionInRoot().y },
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                // The MapLibre attribution "i" is drawn by the map in this 28 dp slot, centred on the pill:
                // an opaque pill over it would hide it (EVD-057).
                Spacer(Modifier.width(28.dp))
                ChromeSurface(
                    onClick = onShowCredits,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.height(28.dp).onGloballyPositioned { creditBottomPx = it.positionInRoot().y + it.size.height }
                        .semantics { contentDescription = "Map credits: OpenStreetMap contributors" },
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text("© OpenStreetMap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.weight(1f))
                // Hidden while the picker is open, so locate-me never leaves the thumb zone (P1-6).
                AnimatedVisibility(visible = !pickerOpen, enter = fadeIn(tween(motionMs(150))), exit = fadeOut(tween(motionMs(150)))) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (selected?.is3D == true) {
                            ChromeSurface(
                                onClick = {
                                    onFlatChange(!flat)
                                    if (flat) onCameraRequest(CameraRequest.ZoomAtLeast(ZOOM_3D))
                                },
                                modifier = Modifier.size(48.dp).semantics { contentDescription = if (flat) "Switch to 3D view" else "Switch to flat 2D view" },
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Icon(if (flat) KairosIcons.Map else KairosIcons.ViewInAr, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                                    Text(if (flat) "2D" else "3D", fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        LocateFab(locate, onLocateMe)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            aboveSlot()
            val enterMs = motionMs(250)
            val exitMs = motionMs(200)
            AnimatedContent(
                // A tall occupant scrolls inside the slot, so the slot and the rail above it never
                // reach the top row (QA F5: in landscape the trip card filled the screen).
                modifier = Modifier.heightIn(max = slotMaxHeight()).verticalScroll(rememberScrollState()),
                targetState = if (pickerOpen) PickerKey else slotKey,
                transitionSpec = {
                    (slideInVertically(tween(enterMs, easing = EmphasizedDecelerate)) { it / 4 } + fadeIn(tween(enterMs)))
                        .togetherWith(slideOutVertically(tween(exitMs, easing = EmphasizedAccelerate)) { it / 4 } + fadeOut(tween(exitMs)))
                },
                label = "bottom-slot",
            ) { key ->
                if (key == PickerKey) {
                    SkinPickerCard(skins, selectedSkin, onSelectSkin, onClose = { pickerOpen = false })
                } else {
                    bottomSlot()
                }
            }
        }
    }
}

private object PickerKey

/**
 * The bottom slot's most height: the screen less the top row, the right rail and the margins
 * (about 300 dp), and at most half the screen in landscape. Never under 120 dp.
 */
@Composable
private fun slotMaxHeight(): androidx.compose.ui.unit.Dp {
    val config = LocalConfiguration.current
    val h = config.screenHeightDp
    val room = (h - 300).coerceAtLeast(120)
    val landscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    return (if (landscape) minOf(room, h / 2).coerceAtLeast(120) else room).dp
}

/** 3D buildings start at z13 (skin styles); the 3D button opens a little closer so they read as a city (KC-181). */
private const val ZOOM_3D = 15.5

@Composable
private fun SkinPill(skins: List<SkinMeta>, selected: SkinMeta?, onOpen: () -> Unit, onSelectSkin: (String) -> Unit, tilted: Boolean, maxWidthDp: Int) {
    val ordered = SkinNames.sorted(skins)
    val index = ordered.indexOfFirst { it.id == selected?.id }
    fun step(by: Int) {
        if (ordered.isEmpty()) return
        onSelectSkin(ordered[((if (index < 0) 0 else index) + by).mod(ordered.size)].id)
    }
    var drag by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val name = selected?.let { SkinNames.of(it.id) } ?: "Map style"
    ChromeSurface(
        onClick = onOpen,
        modifier = Modifier.height(48.dp).widthIn(min = 120.dp, max = maxWidthDp.dp)
            .draggable(
                rememberDraggableState { drag += it },
                Orientation.Horizontal,
                onDragStarted = { drag = 0f },
                onDragStopped = { velocity ->
                    if (drag < -threshold || velocity < -600f) {
                        step(1)
                    } else if (drag > threshold || velocity > 600f) {
                        step(-1)
                    }
                    drag = 0f
                },
            )
            .semantics {
                contentDescription = "Map style: $name. Double-tap to open map styles."
                customActions = listOf(
                    CustomAccessibilityAction("Next map style") {
                        step(1)
                        true
                    },
                    CustomAccessibilityAction("Previous map style") {
                        step(-1)
                        true
                    },
                )
            },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(KairosIcons.Layers, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Crossfade(name, animationSpec = tween(motionMs(150)), label = "skin-name", modifier = Modifier.weight(1f, fill = false)) {
                Text(it, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (tilted) {
                Spacer(Modifier.width(4.dp))
                ThreeDBadge()
            }
            Icon(KairosIcons.ExpandMore, null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    ChromeSurface(onClick = onClick, modifier = Modifier.size(48.dp).semantics { contentDescription = description }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun LocateFab(state: LocateState, onClick: () -> Unit) {
    val description = when (state) {
        LocateState.FOLLOWING -> "Stop following my location"
        LocateState.DENIED -> "Location is off. Show my location"
        else -> "Show my location"
    }
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(56.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (state) {
                LocateState.SEARCHING -> {
                    CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 2.dp)
                    Icon(KairosIcons.LocationSearching, null)
                }
                LocateState.FOLLOWING -> Icon(KairosIcons.MyLocationFilled, null)
                LocateState.DENIED -> Icon(KairosIcons.LocationDisabled, null)
                LocateState.IDLE -> Icon(KairosIcons.MyLocation, null)
            }
        }
    }
}

/** The skin picker in the bottom slot: non-modal, so the map stays visible while comparing (§3.3). */
@Composable
private fun SkinPickerCard(skins: List<SkinMeta>, selectedId: String, onSelect: (String) -> Unit, onClose: () -> Unit) {
    ChromeSurface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.Center) {
                HorizontalDivider(Modifier.width(32.dp), thickness = 4.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Map style", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                // The picker stays open after a pick so skins can be compared (§3.3); "Done" says how to leave.
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close map styles" }) {
                    Icon(KairosIcons.Close, null)
                }
            }
            SkinPickerGrid(skins, selectedId, onSelect, Modifier.padding(end = 12.dp, top = 8.dp))
        }
    }
}
