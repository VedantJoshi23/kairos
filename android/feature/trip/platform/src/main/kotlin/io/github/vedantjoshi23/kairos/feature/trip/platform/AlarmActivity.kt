package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.os.UserManager
import android.text.format.DateFormat
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.core.designsystem.ThemeMode
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlertText
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.serviceIntent
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The full-screen alarm, shown over the lock screen (Law 14: large targets, TalkBack
 * labels; UX-BRIEF §3.7). Always dark, whatever the app theme. Direct-boot aware: before
 * unlock it only shows the interrupted alert, and acting on it opens the app after unlock.
 * It reads no credential-encrypted storage: only intent extras and in-memory trip status.
 */
class AlarmActivity : ComponentActivity() {
    /** The alert on screen; a newer alert delivered to this singleTop activity replaces it. */
    private var shown by mutableStateOf(Shown(AlertKind.ARRIVAL, null, null, null, null, null))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setBackgroundDrawable(ColorDrawable(ALARM_BG))
        shown = read(intent)
        val touchExploration = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        setContent {
            KairosTheme(mode = ThemeMode.DARK) {
                val current = shown
                val unlocked = remember(current) { getSystemService(UserManager::class.java)?.isUserUnlocked ?: true }
                AlarmScreen(
                    shown = current,
                    unlocked = unlocked,
                    tapGuardOff = touchExploration,
                    onDismiss = { send(TripService.ACTION_DISMISS, current.alarmId) },
                    onSnooze = { send(TripService.ACTION_SNOOZE, current.alarmId) },
                    onAck = { ack(current.kind) },
                    onResume = {
                        InterruptedNotifier.clear(this@AlarmActivity)
                        openApp()
                    },
                    onEndTrip = { endTrip(current.kind) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shown = read(intent)
    }

    private fun read(intent: Intent): Shown = Shown(
        kind = AlertKind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: AlertKind.ARRIVAL.name),
        alarmId = intent.getStringExtra(EXTRA_ALARM),
        radiusM = intent.getDoubleExtra(EXTRA_RADIUS_M, -1.0).takeIf { it > 0 },
        distanceM = intent.getDoubleExtra(EXTRA_DISTANCE_M, -1.0).takeIf { it >= 0 },
        title = intent.getStringExtra(EXTRA_TITLE),
        description = intent.getStringExtra(EXTRA_DESCRIPTION),
    )

    private fun send(action: String, alarmId: String?) {
        startService(serviceIntent(action).putExtra(TripService.EXTRA_ALARM, alarmId))
        finish()
    }

    private fun ack(kind: AlertKind) {
        startService(serviceIntent(TripService.ACTION_ACK).putExtra(TripService.EXTRA_KIND, kind.name))
        finish()
    }

    /** "End trip" on the still-travelling prompt: clear the prompt, then the existing ACTION_END (R2). */
    private fun endTrip(kind: AlertKind) {
        startService(serviceIntent(TripService.ACTION_ACK).putExtra(TripService.EXTRA_KIND, kind.name))
        startService(serviceIntent(TripService.ACTION_END))
        finish()
    }

    private fun openApp() {
        packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it.putExtra(EXTRA_RESUME, true)) }
        finish()
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val EXTRA_ALARM = "alarm"
        const val EXTRA_RESUME = "kairos.resume"

        /** Optional: the ringing alarm's distance, for "Within 10 km of …". */
        const val EXTRA_RADIUS_M = "kairos.radiusM"

        /** Optional: the latest straight-line distance, for "Now 9.6 km away". */
        const val EXTRA_DISTANCE_M = "kairos.distanceM"

        /** Optional: "<alarm name> · <stop name>" (FEAT-ALARM-CUSTOMISATION §3). In memory only, never logged. */
        const val EXTRA_TITLE = "kairos.title"

        /** Optional: the alarm's description, shown under the title. */
        const val EXTRA_DESCRIPTION = "kairos.description"

        private val ALARM_BG = 0xFF0A0F16.toInt()

        fun intent(
            context: Context,
            kind: AlertKind,
            alarmId: String?,
            radiusM: Double? = null,
            distanceM: Double? = null,
            title: String? = null,
            description: String? = null,
        ): Intent =
            Intent(context, AlarmActivity::class.java)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(EXTRA_ALARM, alarmId)
                .apply {
                    if (radiusM != null) putExtra(EXTRA_RADIUS_M, radiusM)
                    if (distanceM != null) putExtra(EXTRA_DISTANCE_M, distanceM)
                    if (title != null) putExtra(EXTRA_TITLE, title)
                    if (description != null) putExtra(EXTRA_DESCRIPTION, description)
                }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

private data class Shown(
    val kind: AlertKind,
    val alarmId: String?,
    val radiusM: Double?,
    val distanceM: Double?,
    val title: String?,
    val description: String?,
)

/** Kinds differ by ring shape and icon, not colour alone (STD-ACCESSIBILITY rule 3). */
private data class KindStyle(val accent: Color, val icon: ImageVector)

private fun styleOf(kind: AlertKind): KindStyle = when (kind) {
    AlertKind.ARRIVAL -> KindStyle(Brand.Amber, KairosIcons.Alarm)
    AlertKind.LOCATION_LOST -> KindStyle(Brand.Coral, KairosIcons.LocationOff)
    AlertKind.TRIP_INTERRUPTED -> KindStyle(Brand.Coral, KairosIcons.RestartAlt)
    AlertKind.STALE_TRIP_PROMPT -> KindStyle(Brand.TealLight, KairosIcons.Schedule)
}

private const val TAP_GUARD_MS = 500L

@Composable
private fun AlarmScreen(
    shown: Shown,
    unlocked: Boolean,
    tapGuardOff: Boolean,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onAck: () -> Unit,
    onResume: () -> Unit,
    onEndTrip: () -> Unit,
) {
    val kind = shown.kind
    // Taps in the first 500 ms after the screen is drawn are ignored (pocket and wake-up
    // mis-taps). TalkBack users are never delayed.
    var shownAt by remember(shown) { mutableStateOf(0L) }
    LaunchedEffect(shown) {
        withFrameNanos { }
        shownAt = SystemClock.uptimeMillis()
    }
    fun guarded(action: () -> Unit): () -> Unit = {
        if (tapGuardOff || (shownAt != 0L && SystemClock.uptimeMillis() - shownAt >= TAP_GUARD_MS)) action()
    }

    val status by TripService.status.collectAsState()
    val soundFailed by AlarmSound.soundFailed.collectAsState()
    val title = shown.title?.takeIf { kind == AlertKind.ARRIVAL } ?: AlertText.title(kind)
    val detail = when (kind) {
        AlertKind.ARRIVAL -> {
            val s = status
            arrivalDetail(shown, s?.label, s?.armedRadiiM.orEmpty(), s?.allRadiiM.orEmpty()) ?: AlertText.body(kind)
        }
        else -> AlertText.body(kind)
    }
    val style = styleOf(kind)

    Surface(Modifier.fillMaxSize(), color = Brand.AlarmBg, contentColor = Brand.AlarmOn) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val minHeight = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = minHeight).padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Clock()
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MomentRing(kind, style)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Brand.AlarmOn,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics {
                                heading()
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                        // The alarm's description sits right under its name (FEAT-ALARM-CUSTOMISATION §3).
                        shown.description?.takeIf { kind == AlertKind.ARRIVAL }?.let { description ->
                            Text(
                                description,
                                style = MaterialTheme.typography.titleMedium,
                                color = Brand.AlarmOn,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            detail,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Brand.AlarmMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (soundFailed) {
                            // R28: even the bundled tone failed; vibration and this screen continue.
                            Text(
                                "Sound failed: alarm still active",
                                style = MaterialTheme.typography.titleMedium,
                                color = Brand.Coral,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                            )
                        }
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (kind) {
                            AlertKind.ARRIVAL -> {
                                AlarmButton(
                                    text = "Dismiss",
                                    icon = KairosIcons.AlarmOff,
                                    description = "Dismiss arrival alarm",
                                    container = Brand.Amber,
                                    content = Brand.Ink,
                                    minHeight = 64.dp,
                                    onClick = guarded(onDismiss),
                                )
                                AlarmButton(
                                    text = "Snooze 2 min",
                                    icon = KairosIcons.Snooze,
                                    description = "Snooze arrival alarm for 2 minutes",
                                    container = Brand.AlarmTonal,
                                    content = Brand.AlarmOn,
                                    minHeight = 72.dp,
                                    onClick = guarded(onSnooze),
                                )
                            }
                            AlertKind.LOCATION_LOST -> AlarmButton(
                                text = "I'm awake",
                                icon = null,
                                description = null,
                                container = Brand.Coral,
                                content = Brand.OnCoral,
                                minHeight = 72.dp,
                                onClick = guarded(onAck),
                            )
                            AlertKind.TRIP_INTERRUPTED -> AlarmButton(
                                text = if (unlocked) "Open Kairos to resume" else "Unlock to resume",
                                icon = null,
                                description = null,
                                container = Brand.Coral,
                                content = Brand.OnCoral,
                                minHeight = 72.dp,
                                onClick = guarded(onResume),
                            )
                            AlertKind.STALE_TRIP_PROMPT -> {
                                AlarmButton(
                                    text = "End trip",
                                    icon = null,
                                    description = null,
                                    container = Color.Transparent,
                                    content = Brand.AlarmOn,
                                    minHeight = 64.dp,
                                    outlined = true,
                                    onClick = guarded(onEndTrip),
                                )
                                AlarmButton(
                                    text = "Keep trip",
                                    icon = null,
                                    description = null,
                                    container = Brand.TealLight,
                                    content = Brand.Ink,
                                    minHeight = 72.dp,
                                    onClick = guarded(onAck),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * "Within 10 km of <label>", plus "Now 9.6 km away" when known and the alarms still armed
 * (R2). The ringing radius comes from the intent when given; otherwise it is the smallest
 * radius that is no longer armed, which the traveller is inside by definition.
 */
private fun arrivalDetail(shown: Shown, label: String?, armedM: List<Double>, allM: List<Double>): String? {
    if (label == null) return null
    val ringing = shown.radiusM ?: run {
        val notArmed = allM.toMutableList()
        armedM.forEach { notArmed.remove(it) }
        notArmed.minOrNull()
    } ?: return null
    val lines = mutableListOf("Within ${DistanceFormat.radius(ringing)} of $label")
    shown.distanceM?.let { lines += "Now ${DistanceFormat.remaining(it)} away" }
    if (armedM.isNotEmpty()) {
        val list = armedM.sortedDescending().joinToString(", ") { DistanceFormat.radius(it) }
        lines += if (armedM.size == 1) "1 more alarm armed ($list)" else "${armedM.size} more alarms armed ($list)"
    }
    return lines.joinToString("\n")
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val time = remember(is24) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", Locale.getDefault()) }
    val date = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }
    val small = LocalConfiguration.current.screenHeightDp < 640
    val clockStyle = if (small) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayLarge
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 16.dp)) {
        Text(now.format(time), style = clockStyle.tabular, color = Brand.AlarmOn, textAlign = TextAlign.Center)
        Text(now.format(date), style = MaterialTheme.typography.labelLarge, color = Brand.AlarmMuted, textAlign = TextAlign.Center)
    }
}

/** The brand ring drawn large: solid, dashed or gapped per kind, pulsing unless motion is reduced. */
@Composable
private fun MomentRing(kind: AlertKind, style: KindStyle) {
    val pulse: State<Float>? = if (LocalReducedMotion.current) {
        null
    } else {
        rememberInfiniteTransition(label = "ring").animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(600, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)), RepeatMode.Reverse),
            label = "pulse",
        )
    }
    Box(
        Modifier.size(200.dp).graphicsLayer {
            val s = pulse?.value ?: 1f
            scaleX = s
            scaleY = s
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 10.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            when (kind) {
                AlertKind.LOCATION_LOST -> drawCircle(
                    color = style.accent,
                    radius = radius,
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 8.dp.toPx()), 0f)),
                )
                // A 90° gap centred at the top (Compose angles: 0° is 3 o'clock, clockwise).
                AlertKind.TRIP_INTERRUPTED -> drawArc(
                    color = style.accent,
                    startAngle = -45f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // The brand "moment ring": a 300° arc with the traveller in the 60° gap at upper right.
                AlertKind.ARRIVAL -> {
                    drawArc(
                        color = style.accent,
                        startAngle = -15f,
                        sweepAngle = 300f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    val a = Math.toRadians(-45.0)
                    drawCircle(
                        color = Brand.TealLight,
                        radius = 12.dp.toPx(),
                        center = Offset(center.x + radius * kotlin.math.cos(a).toFloat(), center.y + radius * kotlin.math.sin(a).toFloat()),
                    )
                }
                else -> drawCircle(color = style.accent, radius = radius, style = Stroke(width = stroke))
            }
        }
        Icon(style.icon, contentDescription = null, tint = style.accent, modifier = Modifier.size(56.dp))
    }
}

@Composable
private fun AlarmButton(
    text: String,
    icon: ImageVector?,
    description: String?,
    container: Color,
    content: Color,
    minHeight: Dp,
    onClick: () -> Unit,
    outlined: Boolean = false,
) {
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = minHeight)
        .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
    val label: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = content),
            border = BorderStroke(1.5.dp, content),
        ) { label() }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        ) { label() }
    }
}
