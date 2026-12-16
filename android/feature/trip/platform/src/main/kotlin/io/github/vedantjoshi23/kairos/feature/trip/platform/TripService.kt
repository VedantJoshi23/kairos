package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.vedantjoshi23.kairos.core.eventbus.EventBus
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.LocationSource
import io.github.vedantjoshi23.kairos.feature.trip.api.TripLifecycle
import io.github.vedantjoshi23.kairos.feature.trip.data.AlarmDefaultsStore
import io.github.vedantjoshi23.kairos.feature.trip.data.LockScreenStore
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.data.TripSummaryStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmState
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.Destination
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ElapsedClock
import io.github.vedantjoshi23.kairos.feature.trip.domain.ErrandText
import io.github.vedantjoshi23.kairos.feature.trip.domain.Fix
import io.github.vedantjoshi23.kairos.feature.trip.domain.FixSource
import io.github.vedantjoshi23.kairos.feature.trip.domain.Heartbeat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingingCard
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEffect
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEvent
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmEditNotice
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Channels
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.Notifications
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.PhoneAlertAdapter
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.notifySafely
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.serviceIntent
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.BootCount
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.SafetyTiming
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.ServiceLiveness
import io.github.vedantjoshi23.kairos.feature.trip.platform.boot.Watchdog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

/**
 * The single trip session (R2), as a user-started foreground service of type location.
 * It is started only from a foreground user action; there is no automatic restart (R5).
 */
@AndroidEntryPoint
class TripService : LifecycleService() {
    @Inject lateinit var locationSource: LocationSource

    @Inject lateinit var bus: EventBus

    private lateinit var alerts: PhoneAlertAdapter
    private var session: TripSession? = null
    private var jobs = mutableListOf<Job>()

    /** Elapsed realtime, the clock of every fix: a pending R4 alarm's confirming fix is at most 30 s old on it. */
    private val elapsedClock = ElapsedClock { SystemClock.elapsedRealtime() }

    /** The app's alarm defaults, kept current for fire time (FEAT-ALARM-CUSTOMISATION; R28). */
    @Volatile private var alarmDefaults = AlarmDefaults()

    /** "Show stop details on the lock screen" (FEAT-ERRAND-TRIP §6), carried to the alarm screen in [status]. */
    @Volatile private var showDetailsOnLockScreen = true

    override fun onCreate() {
        super.onCreate()
        Channels.ensure(this)
        alerts = PhoneAlertAdapter(this, AlarmSound(this)) { alarmDefaults }
        // Not on the guard: unreadable defaults are not a safety failure; the bundled tone rings (R28).
        lifecycleScope.launch { runCatching { AlarmDefaultsStore.flow(this@TripService).collect { alarmDefaults = it } } }
        // Not on the guard either: an unreadable setting reads as the default (details shown).
        lifecycleScope.launch {
            runCatching {
                LockScreenStore.flow(this@TripService).collect { show ->
                    showDetailsOnLockScreen = show
                    _status.value = _status.value?.copy(showDetailsOnLockScreen = show)
                }
            }
        }
    }

    /**
     * Safety-path error boundary (STD-CODE rule 5; Law 1): any failure becomes a loud
     * "Trip alarm interrupted" alert, never a silent death.
     */
    private val guard = CoroutineExceptionHandler { _, e -> onSafetyFailure("coroutine", e) }

    private fun onSafetyFailure(where: String, e: Throwable) {
        android.util.Log.e(TAG, "trip safety path failed in $where: ${e::class.java.simpleName}", e)
        val s = session
        val raised = s != null &&
            runCatching {
                alerts.raise(io.github.vedantjoshi23.kairos.feature.trip.domain.Alert(AlertKind.TRIP_INTERRUPTED, s.tripId))
            }.isSuccess
        if (!raised) {
            val record = s?.let { runCatching { it.bootRecord(null) }.getOrNull() }
            InterruptedNotifier.raise(this, s?.destination?.label ?: "your destination", record?.armedStopLabels.orEmpty(), record?.armedStopCount ?: 0)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        try {
            // The starts come through startForegroundService: Android needs startForeground within
            // seconds, before any async work (a resume reads trip.db first), or it kills the app (QA F1).
            if (intent?.action in FOREGROUND_STARTS) promote()
            handle(intent)
        } catch (e: Exception) {
            onSafetyFailure("onStartCommand", e)
        }
        // A resume is still restoring: it stops the service itself if nothing is left to resume.
        if (session == null && !resuming) stopEmpty()
        // Never restarted by the system: a dead session is reported loudly instead (R25).
        return START_NOT_STICKY
    }

    /** Puts the service in the foreground at once, with the trip notification or a "Resuming trip…" placeholder. */
    private fun promote() {
        val notification = session?.let { ongoing(it) } ?: placeholder()
        ServiceCompat.startForeground(this, FOREGROUND_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
    }

    private fun placeholder(): Notification = NotificationCompat.Builder(this, Channels.TRIP)
        .setSmallIcon(R.drawable.ic_stat_kairos)
        .setColor(Notifications.BRAND_AMBER)
        .setContentTitle("Resuming trip…")
        .setOngoing(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    /** No session: leave the foreground (if promoted) and stop. Nothing armed is left behind here. */
    private fun stopEmpty() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * The service is going away. Without [finish] (the system or a test stopped it), the trip was
     * not ended: the in-memory status must not claim a running trip, and the boot record stays
     * armed so the watchdog raises "Trip alarm interrupted" (R25).
     */
    override fun onDestroy() {
        if (session != null) {
            session = null
            _active.value = false
            ServiceLiveness.running = false
            _status.value = null
        }
        super.onDestroy()
    }

    private fun handle(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_START -> start(intent)
            ACTION_RESUME -> resume()
            ACTION_DISMISS -> intent.getStringExtra(EXTRA_ALARM)?.let { applyEffects(session?.dismiss(AlarmId(it), SystemClock.elapsedRealtime()).orEmpty()) }
            ACTION_SNOOZE -> intent.getStringExtra(EXTRA_ALARM)?.let { applyEffects(session?.snooze(AlarmId(it), SystemClock.elapsedRealtime()).orEmpty()) }
            ACTION_ACK -> intent.getStringExtra(EXTRA_KIND)?.let { applyEffects(session?.acknowledge(AlertKind.valueOf(it)).orEmpty()) }
            ACTION_END -> applyEffects(session?.end().orEmpty())
            ACTION_CHANGE_MODE -> changeMode(intent)
            ACTION_START_PLAN -> startPlan(intent)
            else -> editErrand(intent)
        }
    }

    /**
     * Arms a plan of stops (FEAT-ERRAND-TRIP §4 `arm(plan)`): every alarm of every stop at once
     * (ADR-0011 point 2). The plan sheet has run pre-flight and the R4 dialog per stop, so the
     * alarms the user armed inside their radius come as PENDING_ARRIVAL (DIV-009).
     */
    private fun startPlan(intent: Intent) {
        if (session != null) return
        val stops = PlanExtras.stops(intent, EXTRA_STOPS)
        if (stops.isEmpty()) return
        val mode = TravelMode.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_MODE) } ?: TravelMode.RAIL
        val (s, effects) = TripSession.start(TripId(UUID.randomUUID().toString()), mode, stops, SystemClock.elapsedRealtime(), elapsedClock)
        begin(s, effects)
    }

    /**
     * A stop edit during a trip (FEAT-ERRAND-TRIP §3): add, edit, remove, reorder, tick, done.
     * Each goes through the session, which keeps every other alarm armed and evaluated (Law 2;
     * Invariant 14). An edit the session refuses (a cap, a stale order) changes nothing, and the
     * trip runs on: it is not a safety failure, so it raises no alert (Law 1).
     */
    private fun editErrand(intent: Intent) {
        val s = session ?: return
        if (intent.action == ACTION_EDIT_ALARMS) {
            editAlarms(s, intent)
            return
        }
        val effects = try {
            errandEdit(s, intent, SystemClock.elapsedRealtime())
        } catch (e: IllegalArgumentException) {
            android.util.Log.w(TAG, "errand edit refused", e)
            null
        }
        if (effects != null) {
            applyEffects(effects)
            refreshOngoing()
        }
    }

    /**
     * An "Edit alarms" save (UX-15; DIV-025). The session takes every stop or none; the outcome goes into the
     * status, where it stays until the next save, so the app can say "Alarms not changed" even after it was
     * recreated. A refused save with the app out of sight also posts a notice (never while an alarm rings).
     */
    private fun editAlarms(s: TripSession, intent: Intent) {
        val result = AlarmEditRequest.run(s, intent, SystemClock.elapsedRealtime()) ?: return
        lastAlarmEdit = result
        applyEffects(emptyList())
        refreshOngoing()
        if (!result.accepted && s.ringing().isEmpty() && !AppForeground.isInFront(this)) AlarmEditNotice.post(this)
    }

    /** The last "Edit alarms" outcome, carried in every status until the next one. */
    private var lastAlarmEdit: AlarmEditResult? = null

    /** One errand edit through the session, or null when the intent lacks what it needs. */
    private fun errandEdit(s: TripSession, intent: Intent, now: Long): List<TripEffect>? {
        val stopId = intent.getStringExtra(EXTRA_STOP)?.let { StopId(it) }
        val order = intent.getStringArrayExtra(EXTRA_ORDER)?.map { StopId(it) }
        return when {
            intent.action == ACTION_ADD_STOP -> PlanExtras.stops(intent, EXTRA_STOPS).firstOrNull()?.let { s.addStop(it, now) }
            intent.action == ACTION_REORDER && order != null -> s.reorderStops(order, now)
            stopId == null -> null
            else -> stopEdit(s, stopId, intent, now)
        }
    }

    private fun stopEdit(s: TripSession, stopId: StopId, intent: Intent, now: Long): List<TripEffect>? {
        val details = intent.getBundleExtra(EXTRA_DETAILS)
        val item = intent.getStringExtra(EXTRA_ITEM)
        return when (intent.action) {
            ACTION_EDIT_STOP -> if (details == null) null else s.editStop(stopId, PlanExtras.details(details), now)
            ACTION_REMOVE_STOP -> s.removeStop(stopId, now)
            ACTION_TICK -> if (item == null) null else s.setItemChecked(stopId, ItemId(item), intent.getBooleanExtra(EXTRA_CHECKED, true), now)
            ACTION_STOP_DONE -> s.markStopDone(stopId, now)
            else -> null
        }
    }

    private fun start(intent: Intent) {
        if (session != null) return
        val dest = Destination(LatLng(intent.getDoubleExtra(EXTRA_LAT, 0.0), intent.getDoubleExtra(EXTRA_LON, 0.0)), intent.getStringExtra(EXTRA_LABEL) ?: "destination")
        val mode = TravelMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: TravelMode.RAIL.name)
        val radii = intent.getDoubleArrayExtra(EXTRA_RADII)?.toList().orEmpty()
        if (radii.isEmpty()) return
        val alarms = radii.map { AlarmId(UUID.randomUUID().toString()) to it }
        val contents = alarms.indices.associate { i -> alarms[i].first to contentExtra(intent, i) }
        val triggers = alarms.indices.associate { i -> alarms[i].first to triggerModeExtra(intent, i) }
        val (s, effects) = TripSession.start(
            TripId(UUID.randomUUID().toString()),
            dest,
            mode,
            alarms,
            SystemClock.elapsedRealtime(),
            contents,
            triggers,
            elapsedClock,
        )
        begin(s, effects)
    }

    /** True while [resume] restores the stored trip; the service must not stop meanwhile. */
    private var resuming = false

    /**
     * R25 resume after an interruption. The service is already in the foreground ([promote]).
     * With nothing armed to resume, the interruption is over: the watchdog is cancelled, the boot
     * record disarmed and the alert cleared, so no false "Trip alarm interrupted" follows. A
     * failure to restore is loud (Law 1) and keeps the watchdog and record armed.
     */
    private fun resume() {
        if (session != null || resuming) return
        resuming = true
        lifecycleScope.launch {
            try {
                val restored = restore()
                if (restored == null) {
                    nothingToResume()
                } else {
                    InterruptedNotifier.clear(this@TripService)
                    begin(restored.first, restored.second)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onSafetyFailure("resume", e)
            } finally {
                resuming = false
                if (session == null) stopEmpty()
            }
        }
    }

    /** The stored trip as a session, or null when there is none with an active alarm. */
    private suspend fun restore(): Pair<TripSession, List<TripEffect>>? {
        val stored = TripStore.activeTrip(this) ?: return null
        val stops = TripRecords.toStops(stored, System.currentTimeMillis(), SystemClock.elapsedRealtime())
        return stops.takeIf { all -> all.any { it.isLive && it.hasActiveAlarm } }?.let {
            TripSession.restore(
                TripId(stored.trip.id),
                TravelMode.valueOf(stored.trip.mode),
                it,
                SystemClock.elapsedRealtime(),
                r3SpeedCapMps = stored.trip.r3SpeedCapMps,
                clock = elapsedClock,
            )
        }
    }

    private suspend fun nothingToResume() {
        Watchdog.cancel(this)
        InterruptedNotifier.clear(this)
        val app = applicationContext
        withContext(Dispatchers.IO + NonCancellable) { runCatching { BootRecordStore.clear(app) } }
    }

    /**
     * A mid-trip mode change from the trip card (FEAT-COMMUTE-MODE §3; R29). It only makes
     * behaviour earlier, so it applies whatever the caller's advisory pre-flight found, and it
     * publishes nothing: [status] carries the mode. An unknown mode is ignored.
     */
    private fun changeMode(intent: Intent) {
        val mode = TravelMode.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_MODE) } ?: return
        val s = session ?: return
        applyEffects(s.changeTripMode(mode))
    }

    private fun begin(s: TripSession, effects: List<TripEffect>) {
        session = s
        _active.value = true
        ServiceLiveness.running = true
        ServiceCompat.startForeground(this, FOREGROUND_ID, ongoing(s), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        // A fresh watchdog period for this trip: one left armed by an interrupted trip never fires
        // mid-trip on its old schedule, and that trip's alert is superseded by this one (QA F1).
        Watchdog.cancel(this)
        InterruptedNotifier.clear(this)
        applyEffects(effects)
        jobs += lifecycleScope.launch(guard) {
            locationSource.fixes(tripActive = true).collect { dto ->
                val fix = Fix(dto.position, dto.accuracyM, dto.elapsedMs, if (dto.fromNetwork) FixSource.NETWORK else FixSource.GPS)
                applyEffects(session?.onFix(fix).orEmpty())
                refreshOngoing()
                // After the alarm path has run: a one-way copy for display-only readers (guidance). Never suspends or waits.
                _fixes.tryEmit(dto)
            }
        }
        jobs += lifecycleScope.launch(guard) {
            while (isActive) {
                applyEffects(session?.onTick(SystemClock.elapsedRealtime()).orEmpty())
                delay(15_000)
            }
        }
        jobs += lifecycleScope.launch(guard) {
            while (isActive) {
                writeHeartbeat()
                delay(SafetyTiming.HEARTBEAT_INTERVAL_MS)
            }
        }
        Watchdog.schedule(this, SafetyTiming.WATCHDOG_ARMED_DELAY_MS)
    }

    private fun applyEffects(effects: List<TripEffect>) {
        val s = session ?: return
        for (effect in effects) {
            when (effect) {
                is TripEffect.Raise -> alerts.raise(effect.alert)
                is TripEffect.Clear -> alerts.clear(effect.alert)
                is TripEffect.Publish -> publish(effect.event)
            }
        }
        persist(s)
        if (s.ended) finish()
    }

    private fun publish(event: TripEvent) {
        when (event) {
            is TripEvent.TripStarted -> bus.publish(TripLifecycle.Started(event.tripId))
            is TripEvent.TripEnded -> bus.publish(TripLifecycle.Ended(event.tripId))
            is TripEvent.TripResumed -> bus.publish(TripLifecycle.Resumed(event.tripId))
            else -> bus.publish(event)
        }
    }

    private fun persist(s: TripSession) {
        val stored = TripRecords.toStored(s, System.currentTimeMillis(), SystemClock.elapsedRealtime())
        lifecycleScope.launch(guard) { TripStore.save(this@TripService, stored) }
        _status.value = if (s.ended) null else statusOf(s)
        writeHeartbeat()
    }

    /** What the trip card shows; for an errand, every stop in the visit order with its state and ticks. */
    private fun statusOf(s: TripSession): Status = Status(
        s.destination.position.lat,
        s.destination.position.lon,
        s.destination.label,
        armedRadiiM = s.alarms.filter { it.state == AlarmState.ARMED }.map { it.radiusM },
        allRadiiM = s.alarms.map { it.radiusM },
        mode = s.mode,
        errand = s.isErrand,
        nextStopId = s.nextStop.id.value,
        ringing = s.ringing(),
        showDetailsOnLockScreen = showDetailsOnLockScreen,
        lastAlarmEdit = lastAlarmEdit,
        snoozed = s.alarms.count { it.state == AlarmState.SNOOZED },
        ringsNearM = s.nextStop.takeIf { st -> st.alarms.any { it.state == AlarmState.ARMED && it.triggerMode != AlarmTriggerMode.RADIUS } }
            ?.let { s.arrivalDistanceM(it.id) },
        stops = s.stops.filter { it.isLive }.map { st ->
            StopStatus(
                id = st.id.value,
                name = st.name,
                lat = st.position.lat,
                lon = st.position.lon,
                state = st.state,
                note = st.note,
                items = st.items,
                armedRadiiM = st.alarms.filter { it.state == AlarmState.ARMED }.map { it.radiusM },
                armedAlarmIds = st.alarms.filter { it.state == AlarmState.ARMED }.map { it.id.value },
                alarmCount = st.alarms.size,
                prompt = s.promptFor(st.id),
                doneAtElapsedMs = st.doneAtElapsedMs,
            )
        },
    )

    private fun writeHeartbeat() {
        val s = session ?: return
        val hb = Heartbeat(System.currentTimeMillis(), SystemClock.elapsedRealtime(), BootCount.read(this))
        lifecycleScope.launch(guard) { BootRecordStore.write(this@TripService, s.bootRecord(hb)) }
        // Push the watchdog out on every write: while this process lives it never fires; if the
        // process dies it fires 90 s after the last write and raises R25 (DIV-030, ADR-0005 v1.1.0).
        Watchdog.schedule(this, SafetyTiming.WATCHDOG_ARMED_DELAY_MS)
    }

    private fun finish() {
        // The summary card's content (FEAT-ERRAND-TRIP §3), taken before the session goes. A
        // one-stop trip without items has none, which also clears an older one.
        val summary = runCatching { session?.summary() }.getOrNull()
        Watchdog.cancel(this)
        alerts.clearAll()
        jobs.forEach { it.cancel() }
        jobs.clear()
        // Off lifecycleScope: stopSelf() below cancels it, and a cancelled clear would leave the
        // record armed, so the watchdog or a reboot would raise a false R25 alert.
        val app = applicationContext
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { runCatching { BootRecordStore.clear(app) } }
        // A record of the ended trip only: writing it keeps nothing running (Law 3).
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { runCatching { TripSummaryStore.set(app, summary) } }
        session = null
        _active.value = false
        ServiceLiveness.running = false
        _status.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** The last text shown in the trip notification, so a fix only re-posts it when it changed. */
    private var ongoingText: String? = null

    /** Whether the notification's "End trip" asks first, as last posted. */
    private var ongoingAsks: Boolean? = null

    /** J3 step 6: live distance and next alarm, at most one update per fix, never alerting. */
    private fun refreshOngoing() {
        val s = session ?: return
        if (s.ended || (ongoingTextFor(s) == ongoingText && s.endNeedsConfirmation == ongoingAsks)) return
        NotificationManagerCompat.from(this).notifySafely(FOREGROUND_ID) { ongoing(s) }
    }

    /**
     * The notification's "End trip". While any stop still has an armed or ringing alarm it opens
     * the app to the trip card's "End this trip?" dialog (UX-BRIEF §3.6), so one stray tap in the
     * shade never silently turns the alarms off (Law 1). With none left it ends the trip (R2).
     */
    private fun endAction(s: TripSession): PendingIntent {
        val confirm = if (s.endNeedsConfirmation) confirmEndIntent(this) else null
        ongoingAsks = confirm != null
        return if (confirm != null) {
            PendingIntent.getActivity(this, 2, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        } else {
            PendingIntent.getService(this, 1, serviceIntent(ACTION_END), PendingIntent.FLAG_IMMUTABLE)
        }
    }

    private fun ongoingTextFor(s: TripSession): String {
        // FEAT-ERRAND-TRIP §3: "Errand · 3 stops · next: Grocer A, 1.2 km", straight-line (Law 2).
        if (s.isErrand) return ErrandText.notification(s.stops.count { it.isLive }, s.nextStop.name, s.lastKnownDistanceM)
        val distance = s.lastKnownDistanceM?.let { "${DistanceFormat.remaining(it)} to go" } ?: "Waiting for location"
        val next = s.alarms.filter { it.state == AlarmState.ARMED }.maxOfOrNull { it.radiusM }
        return if (next == null) distance else "$distance · next alarm at ${DistanceFormat.radius(next)}"
    }

    private fun ongoing(s: TripSession): Notification {
        val end = endAction(s)
        val text = ongoingTextFor(s)
        ongoingText = text
        return NotificationCompat.Builder(this, Channels.TRIP)
            .setSmallIcon(R.drawable.ic_stat_kairos)
            .setColor(Notifications.BRAND_AMBER)
            .setContentTitle(if (s.isErrand) "Errand trip" else "Trip to ${s.destination.label}")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "End trip", end)
            .build()
    }

    companion object {
        const val ACTION_START = "kairos.trip.START"
        const val ACTION_RESUME = "kairos.trip.RESUME"
        const val ACTION_DISMISS = "kairos.trip.DISMISS"
        const val ACTION_SNOOZE = "kairos.trip.SNOOZE"
        const val ACTION_ACK = "kairos.trip.ACK"
        const val ACTION_END = "kairos.trip.END"
        const val ACTION_CHANGE_MODE = "kairos.trip.CHANGE_MODE"
        const val ACTION_START_PLAN = "kairos.trip.START_PLAN"
        const val ACTION_ADD_STOP = "kairos.trip.ADD_STOP"
        const val ACTION_EDIT_STOP = "kairos.trip.EDIT_STOP"
        const val ACTION_REMOVE_STOP = "kairos.trip.REMOVE_STOP"
        const val ACTION_REORDER = "kairos.trip.REORDER"
        const val ACTION_TICK = "kairos.trip.TICK"
        const val ACTION_STOP_DONE = "kairos.trip.STOP_DONE"
        const val ACTION_EDIT_ALARMS = "kairos.trip.EDIT_ALARMS"
        const val EXTRA_ALARM_IDS = "alarmIds"
        const val EXTRA_ALARM_STOPS = "alarmStops"
        const val EXTRA_REQUEST = "requestId"

        /** Sent to the app's map activity, not to the service: show the "End this trip?" dialog. */
        const val ACTION_CONFIRM_END = "kairos.trip.CONFIRM_END"
        const val EXTRA_STOPS = "stops"
        const val EXTRA_STOP = "stop"
        const val EXTRA_DETAILS = "details"
        const val EXTRA_ORDER = "order"
        const val EXTRA_ITEM = "item"
        const val EXTRA_CHECKED = "checked"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_LABEL = "label"
        const val EXTRA_MODE = "mode"
        const val EXTRA_RADII = "radii"
        const val EXTRA_ALARM = "alarm"
        const val EXTRA_KIND = "kind"
        const val EXTRA_NAMES = "names"
        const val EXTRA_DESCRIPTIONS = "descriptions"
        const val EXTRA_TONES = "tones"
        const val EXTRA_VIBRATIONS = "vibrations"
        const val EXTRA_TRIGGER_MODES = "triggerModes"
        private const val FOREGROUND_ID = 0x4B52

        /** The actions sent with startForegroundService: each must reach startForeground at once. */
        private val FOREGROUND_STARTS = setOf(ACTION_START, ACTION_START_PLAN, ACTION_RESUME)
        private const val TAG = "KairosTrip"

        /** What the trip card shows: the destination, which alarm radii can still ring, and the trip's mode (R29). */
        data class Status(
            val lat: Double,
            val lon: Double,
            val label: String,
            val armedRadiiM: List<Double>,
            val allRadiiM: List<Double>,
            val mode: TravelMode,
            /** The trip holds, or held, more than one stop (FEAT-ERRAND-TRIP). */
            val errand: Boolean = false,
            /** The first stop in the visit order that is not done or removed. */
            val nextStopId: String? = null,
            /** The live stops in the visit order. */
            val stops: List<StopStatus> = emptyList(),
            /** Every arrival alarm ringing now, newest first: one alarm-screen card each (Invariant 15). */
            val ringing: List<RingingCard> = emptyList(),
            /** "Show stop details on the lock screen" (FEAT-ERRAND-TRIP §3), default on. */
            val showDetailsOnLockScreen: Boolean = true,
            /** The outcome of the last "Edit alarms" save, kept until the next (DIV-025 item 2). */
            val lastAlarmEdit: AlarmEditResult? = null,
            /** Alarms snoozed now: they ring again (Invariant 12), so they have not "all rung". */
            val snoozed: Int = 0,
            /** The next stop's arrival distance when one of its armed alarms was armed inside its radius (R4, R17). */
            val ringsNearM: Double? = null,
        ) {
            override fun toString(): String = "Status(stops=${stops.size}, ringing=${ringing.size}, mode=$mode)"
        }

        /**
         * One stop on the trip card and in the stop list: its state, its ticks, which alarm radii
         * can still ring, and what Remove and Done here ask first ([TripSession.promptFor]).
         * Device-only, in memory (Law 5).
         */
        data class StopStatus(
            val id: String,
            val name: String,
            val lat: Double,
            val lon: Double,
            val state: StopState,
            val note: String?,
            val items: List<ChecklistItem>,
            val armedRadiiM: List<Double>,
            val alarmCount: Int,
            val prompt: StopPrompt,
            /** When "Done here" was applied (monotonic); the most recent one starts a mid-trip Suggest order with no fix (DIV-010 ruling). */
            val doneAtElapsedMs: Long? = null,
            /** The ids of the armed alarms, in the order of [armedRadiiM] (Edit alarms). */
            val armedAlarmIds: List<String> = emptyList(),
        ) {
            override fun toString(): String = "StopStatus(id=$id, state=$state, items=${items.size})"
        }

        private val _status = MutableStateFlow<Status?>(null)
        val status: StateFlow<Status?> = _status

        private val _fixes = MutableSharedFlow<LocationFixDto>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        /**
         * The trip-scope fixes this service collects, copied out after the trip engine has handled
         * each one (it is a one-way, lossy tap: a slow or absent reader never delays an alarm; Laws 1 and 2).
         * No new location stream is opened for it (Law 3).
         */
        val fixes: SharedFlow<LocationFixDto> = _fixes

        private val _active = MutableStateFlow(false)
        val active: StateFlow<Boolean> = _active

        /**
         * [contents] and [triggerModes] line up with [radiiM]; a missing entry gets the defaults.
         * [triggerModes] holds PENDING_ARRIVAL only for alarms armed through R4's "Arm anyway" (DIV-009).
         */
        fun startIntent(
            context: Context,
            lat: Double,
            lon: Double,
            label: String,
            mode: String,
            radiiM: DoubleArray,
            contents: List<AlarmContent> = emptyList(),
            triggerModes: List<AlarmTriggerMode> = emptyList(),
        ): Intent =
            context.serviceIntent(ACTION_START)
                .putExtra(EXTRA_LAT, lat).putExtra(EXTRA_LON, lon).putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_MODE, mode).putExtra(EXTRA_RADII, radiiM)
                .putExtra(EXTRA_NAMES, contents.map { it.name ?: "" }.toTypedArray())
                .putExtra(EXTRA_DESCRIPTIONS, contents.map { it.description ?: "" }.toTypedArray())
                .putExtra(EXTRA_TONES, contents.map { it.tone?.encoded ?: "" }.toTypedArray())
                .putExtra(EXTRA_VIBRATIONS, contents.map { it.vibration.name }.toTypedArray())
                .putExtra(EXTRA_TRIGGER_MODES, triggerModes.map { it.name }.toTypedArray())

        /**
         * Opens the app's map activity on the "End this trip?" dialog: a distinct action, so an
         * existing task is not just brought forward, and REORDER_TO_FRONT so the running map gets
         * it in onNewIntent without closing a ringing alarm screen. Null without a launcher activity.
         */
        fun confirmEndIntent(context: Context): Intent? =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.component?.let { main ->
                Intent(ACTION_CONFIRM_END)
                    .setComponent(main)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }

        /** Changes the running trip's mode (FEAT-COMMUTE-MODE §3: `changeTripMode`). No trip: nothing happens. */
        fun changeModeIntent(context: Context, mode: TravelMode): Intent = context.serviceIntent(ACTION_CHANGE_MODE).putExtra(EXTRA_MODE, mode.name)

        /** Alarm [i]'s content from a start intent; anything missing or unreadable is a default (never silent). */
        internal fun contentExtra(intent: Intent, i: Int): AlarmContent = AlarmContent.of(
            name = intent.getStringArrayExtra(EXTRA_NAMES)?.getOrNull(i),
            description = intent.getStringArrayExtra(EXTRA_DESCRIPTIONS)?.getOrNull(i),
            tone = ToneRef.parse(intent.getStringArrayExtra(EXTRA_TONES)?.getOrNull(i)),
            vibration = VibrationPatternId.parse(intent.getStringArrayExtra(EXTRA_VIBRATIONS)?.getOrNull(i)),
        )

        /** Alarm [i]'s trigger mode from a start intent; anything missing or unknown is RADIUS (never later, Law 2). */
        internal fun triggerModeExtra(intent: Intent, i: Int): AlarmTriggerMode =
            TripRecords.triggerMode(intent.getStringArrayExtra(EXTRA_TRIGGER_MODES)?.getOrNull(i))
    }
}
