package io.github.vedantjoshi23.kairos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import io.github.vedantjoshi23.kairos.core.config.BootstrapClient
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.designsystem.ThemeMode
import io.github.vedantjoshi23.kairos.core.designsystem.TourKeys
import io.github.vedantjoshi23.kairos.core.designsystem.systemAnimationsOff
import io.github.vedantjoshi23.kairos.core.designsystem.tourTarget
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.api.DevMovementSimulator
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccessProvider
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.LocationSource
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.DeviceClass
import io.github.vedantjoshi23.kairos.feature.map.platform.SkinAssets
import io.github.vedantjoshi23.kairos.feature.map.ui.LocateState
import io.github.vedantjoshi23.kairos.feature.map.ui.MapScreen
import io.github.vedantjoshi23.kairos.feature.map.ui.MapSkins
import io.github.vedantjoshi23.kairos.feature.map.ui.SheetCover
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ResumeLaunch
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.AppForeground
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.InterruptedTrip
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripAlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripCommuteMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripSummaries
import io.github.vedantjoshi23.kairos.feature.trip.ui.ArmContext
import io.github.vedantjoshi23.kairos.feature.trip.ui.ArmTripSheet
import io.github.vedantjoshi23.kairos.feature.trip.ui.CommuteModeChooser
import io.github.vedantjoshi23.kairos.feature.trip.ui.ErrandTripSummary
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanContext
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanSlotCard
import io.github.vedantjoshi23.kairos.feature.trip.ui.RadiusPreview
import io.github.vedantjoshi23.kairos.feature.trip.ui.TravelModeButton
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripModeSection
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripSummaryCard
import io.github.vedantjoshi23.kairos.settings.SettingsDeps
import io.github.vedantjoshi23.kairos.settings.SettingsRoutes
import io.github.vedantjoshi23.kairos.settings.settingsGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The composition root: map, skins, long-press destinations, the trip flow and Settings (J1, J2, J3). */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var location: LocationSource

    @Inject lateinit var access: LocationAccessProvider

    @Inject lateinit var consent: ConsentApi

    @Inject lateinit var simulator: DevMovementSimulator

    /** BC7 routing (slice E5): the stop order and the errand path, offline until the gateway. */
    @Inject lateinit var routing: RoutingApi

    /** BC7 turn-by-turn guidance (slice N2): display and voice only, never read by the trip (Laws 1 and 2). */
    @Inject lateinit var guidanceApp: GuidanceApp

    /** FEAT-LOCATION-CONSENT v1.1.0 §3 (slice R1): no route or order request before the v1.1.0 disclosure. */
    @Inject lateinit var routeGate: RouteDisclosureGate

    /** BC6 place search (slice 3): online through the gateway, offline on the device. */
    @Inject lateinit var places: PlacesApi

    // Lazy: built inside the style error boundary, never during injection; its last-known-good
    // store is in CE storage (STD-CODE rule 3).
    @Inject lateinit var bootstrap: dagger.Lazy<BootstrapClient>

    private val settings by lazy { MapSettings(applicationContext) }

    private val crashSheet = CrashSheetState()

    /** An interrupted trip to resume (bug 14): shown ahead of the crash report, whatever that sheet does. */
    private val resumeOffer = ResumeOfferState()

    /** Settings › "Show the tour": set by Settings, taken by the map when it is back in front (FEAT-GUIDED-TOUR). */
    private val tourRequests = MutableStateFlow(false)

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        crashSheet.save(outState)
    }

    /** This launch carries the resume extra and honours it (DIV-031 C4); the first onStart skips the offer check, then clears it. */
    private var resumingThisLaunch = false

    /** The trip notification's "End trip" asked for the "End this trip?" dialog (TripService.ACTION_CONFIRM_END). */
    private var confirmEndFromNotification by mutableStateOf(false)

    /** The splash stays until the first style is produced, capped at 1 s (UX-BRIEF §2.3; STD-PERFORMANCE). */
    @Volatile private var styleReady = false

    /** The in-app Reduce motion, for the splash's exit (UX-13); false until the setting has been read. */
    @Volatile private var reduceMotionNow: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installAppSplash(this, styleReady = { styleReady }, reduceMotion = { reduceMotionNow })
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        confirmEndFromNotification = savedInstanceState == null && asksToConfirmEnd(intent)
        // DIV-031 C4: the extra is honoured on a fresh launch only, never on a recreation or a relaunch from Recents.
        resumingThisLaunch = ResumeLaunch.honour(
            hasExtra = intent.getBooleanExtra(AlarmActivity.EXTRA_RESUME, false),
            restored = savedInstanceState != null,
            fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0,
        )
        if (resumingThisLaunch) {
            // Resume after an interruption is always a foreground user action (R25, R5).
            startTripService(Intent(this, TripService::class.java).setAction(TripService.ACTION_RESUME))
        }
        // FEAT-SKINNED-MAP §3: refresh the source endpoints in the background with a timeout (Law 9).
        // The map starts on the endpoints known now and restyles only if they change.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { bootstrap.get().refresh() }.onFailure {
                if (it is CancellationException) throw it
                CrashGuard.record(this@MainActivity, "bootstrap", it)
            }
        }
        crashSheet.load(this, savedInstanceState)
        lifecycleScope.launch { settings.reduceMotion.collect { reduceMotionNow = it } }
        val catalog = runCatching { SkinAssets.catalog(this) }.onFailure { CrashGuard.record(this, "skinCatalog", it) }.getOrDefault(emptyList())
        val defaultFlat = DeviceClass.prefers2D(this)
        setContent {
            val theme by settings.theme.collectAsState(initial = ThemeMode.SYSTEM)
            val reduceMotion by settings.reduceMotion.collectAsState(initial = false)
            KairosTheme(mode = theme, reduceMotion = reduceMotion) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val skinId by settings.skin(DEFAULT_SKIN).collectAsState(initial = DEFAULT_SKIN)
                    val flat by settings.flat(defaultFlat).collectAsState(initial = defaultFlat)
                    var styleAttempt by remember { mutableStateOf(0) }
                    val skin = catalog.firstOrNull { it.id == skinId } ?: catalog.firstOrNull { it.id == DEFAULT_SKIN }
                    val endpoints = remember { runCatching { bootstrap.get().resolution }.onFailure { CrashGuard.record(this@MainActivity, "bootstrap", it) }.getOrNull() }
                    val tileUrl = endpoints?.collectAsState()?.value?.config?.tileUrl
                    val style = remember(skin, flat, styleAttempt, tileUrl) { loadStyle(skin, flat, tileUrl).also { styleReady = true } }
                    val nav = rememberNavController()
                    val reduced = reduceMotion || systemAnimationsOff(this@MainActivity)
                    // Keyed on the catalogue only: rebuilding deps would rebuild the graph and could reset the
                    // back stack while Settings is open. A reduce-motion change reaches page transitions on the next launch.
                    val deps = remember(catalog) {
                        SettingsDeps(
                            settings = settings,
                            consent = consent,
                            catalog = catalog,
                            defaultSkin = DEFAULT_SKIN,
                            prefers2D = defaultFlat,
                            tripActive = TripService.active,
                            versionName = BuildConfig.VERSION_NAME,
                            versionCode = BuildConfig.VERSION_CODE,
                            isDebug = BuildConfig.DEBUG,
                            reduceMotion = reduced,
                        ).apply {
                            onShowTour = {
                                tourRequests.value = true
                                nav.popBackStack("map", false)
                            }
                        }
                    }
                    NavHost(
                        navController = nav,
                        startDestination = "map",
                        enterTransition = { fadeIn(tween(if (reduced) 0 else 300)) },
                        exitTransition = { fadeOut(tween(if (reduced) 0 else 300)) },
                    ) {
                        composable("map") {
                            // Owned by the activity, so Dismiss and Delete hold when Settings returns here (QA F3).
                            LaunchedEffect(Unit) { crashSheet.dropIfDeleted(this@MainActivity) }
                            val report = crashSheet.shown(offerPending = resumeOffer.record.value != null)
                            AppRoot(
                                style = style.getOrNull(),
                                styleError = when {
                                    skin == null -> IllegalStateException("No skins were found in the app.")
                                    else -> style.exceptionOrNull()
                                },
                                onRetryStyle = { styleAttempt++ },
                                catalog = catalog,
                                skin = skin,
                                flat = flat,
                                onOpenSettings = { nav.navigate(SettingsRoutes.ROOT) },
                            )
                            ResumeOfferHost(resumeOffer, tripActive = TripService.active.collectAsState().value, onResume = ::resumeInterruptedTrip)
                            // The report waits behind the offer: it is never the only thing shown after a crash.
                            report?.let { r ->
                                CrashSheet(
                                    report = r,
                                    onView = {
                                        crashSheet.report = null
                                        nav.navigate(SettingsRoutes.CRASH)
                                    },
                                    onDismiss = { crashSheet.report = null },
                                )
                            }
                        }
                        settingsGraph(nav, deps)
                    }
                    SystemBarsOffTheMap(nav, window, mapRoute = "map")
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Not setIntent: the launch intent stays the activity's own, so a recreation never re-asks.
        if (asksToConfirmEnd(intent)) confirmEndFromNotification = true
    }

    override fun onStart() {
        super.onStart()
        // An armed trip with no service in this process: the service died without ending it (a crash or a kill).
        // Not on the first start of a launch that is itself resuming it ([AlarmActivity.EXTRA_RESUME]); a trip starting clears the offer.
        if (resumingThisLaunch) {
            resumingThisLaunch = false
        } else {
            lifecycleScope.launch {
                val stored = InterruptedTrip.pending(applicationContext)
                resumeOffer.update(stored, serviceRunning = TripService.active.value)
            }
        }
    }

    /** The offer's Resume: a foreground user action, so the service may start (R25, R5). */
    private fun resumeInterruptedTrip() {
        resumeOffer.clear()
        startTripService(Intent(this, TripService::class.java).setAction(TripService.ACTION_RESUME))
    }

    // The alert adapter opens the alarm screen itself while the app is in front (AppForeground).
    override fun onResume() {
        super.onResume()
        AppForeground.onResume()
    }

    override fun onPause() {
        AppForeground.onPause()
        super.onPause()
    }

    /** Error boundary: a bad style or asset shows an error state, never a crash. */
    private fun loadStyle(skin: SkinMeta?, flat: Boolean, tileUrl: String?): Result<String> = runCatching {
        requireNotNull(skin) { "no skin" }
        requireNotNull(tileUrl) { "no source endpoints" }
        SkinAssets.load(this, skin, tileUrl, flatten = flat)
    }.onFailure { CrashGuard.record(this, "loadStyle", it) }

    /** Error boundary for starting the trip service (e.g. a background-start restriction). */
    private fun startTripService(intent: Intent): Throwable? = runCatching {
        ContextCompat.startForegroundService(this, intent)
    }.onFailure {
        CrashGuard.record(this, "startTripService", it)
    }.exceptionOrNull()

    /**
     * Ends the running trip. A plain startService: the app is in front, and ACTION_END never
     * promotes the service, so startForegroundService would demand a startForeground it never gets.
     */
    private fun endTrip() {
        runCatching { startService(Intent(this, TripService::class.java).setAction(TripService.ACTION_END)) }
            .onFailure { CrashGuard.record(this, "endTrip", it) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppRoot(
        style: String?,
        styleError: Throwable?,
        onRetryStyle: () -> Unit,
        catalog: List<SkinMeta>,
        skin: SkinMeta?,
        flat: Boolean,
        onOpenSettings: () -> Unit,
    ) {
        val scope = rememberCoroutineScope()
        val ctx = LocalContext.current
        val haptics = LocalHapticFeedback.current
        val snackbar = remember { SnackbarHostState() }
        var showDisclosure by remember { mutableStateOf(false) }
        var disclosed by remember { mutableStateOf(false) }
        var declined by remember { mutableStateOf(false) }
        // Asked before = a consent record exists, so a decline or withdrawal still counts after a restart (DIV-027).
        var askedBefore by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            disclosed = consent.isInForce(ConsentKind.LOCATION_DISCLOSURE)
            askedBefore = consent.wasAsked(ConsentKind.LOCATION_DISCLOSURE)
            // Settings' readiness "Fix" for a consent not in force comes back here to show the disclosure.
            if (DisclosureRequest.take() && !disclosed) showDisclosure = true
        }
        val routeConsent = rememberRouteConsent(consent, routeGate)
        var pendingAfterConsent by remember { mutableStateOf<(() -> Unit)?>(null) }
        var me by remember { mutableStateOf<LocationFixDto?>(null) }
        var camera by remember { mutableStateOf<CameraRequest?>(null) }
        // Saved across a configuration change (bug 15): a fold or resize recreates the activity.
        var destination by rememberSavedPin()
        // The pin's name: "Dropped pin" for a long-press, the place's name for a search result.
        var destinationLabel by rememberSaveable { mutableStateOf(PIN_LABEL) }
        var searchOpen by remember { mutableStateOf(false) }
        // The viewport centre once the camera settles: the search bias (FEAT-PLACE-SEARCH §2).
        var viewportCentre by remember { mutableStateOf<LatLng?>(null) }
        // FEAT-ROUTE-PREVIEW (slice 3): shown on the pin card, cleared when the pin changes.
        var routeState by remember { mutableStateOf<RouteState>(RouteState.Idle) }
        // Each drop, even of the same place again, is a new pin: its preview starts afresh (B1).
        var pinDrops by remember { mutableIntStateOf(0) }
        // Layout rework: the running trip shows as a small widget until expanded; kept across rotation.
        var tripExpanded by rememberSaveable { mutableStateOf(false) }
        var arming by rememberSaveable { mutableStateOf(false) }
        var locating by remember { mutableStateOf(false) }
        var following by remember { mutableStateOf(true) }
        var mapError by remember { mutableStateOf<Throwable?>(null) }
        var showCredits by remember { mutableStateOf(false) }
        var permanentlyDenied by remember { mutableStateOf(false) }
        val tripActive by TripService.active.collectAsState()
        val trip by TripService.status.collectAsState()
        val simulating by simulator.active.collectAsState()
        val guide = rememberGuidanceUi(guidanceApp.api, trip?.takeIf { tripActive }, me?.position, routeConsent)
        // FEAT-ERRAND-TRIP §3: the end-of-trip summary, shown until the user closes it (Law 3: it starts nothing).
        val endSummaryFlow = remember { TripSummaries.flow(applicationContext) }
        val endSummary by endSummaryFlow.collectAsState(initial = null)
        val welcomeSeen by settings.welcomeSeen.collectAsState(initial = true)
        val pinHintDone by settings.pinHintDone.collectAsState(initial = true)
        val alarmTones = rememberAlarmToneServices()
        val alarmDefaultsFlow = remember { TripAlarmDefaults.flow(applicationContext) }
        val alarmDefaults by alarmDefaultsFlow.collectAsState(initial = AlarmDefaults())
        // FEAT-COMMUTE-MODE: the remembered mode, null until first chosen. Wrapped so "not loaded
        // yet" never reads as "never chosen" (the chooser must not flash on launch).
        val commuteFlow = remember { TripCommuteMode.flow(applicationContext).map { RememberedMode(it) } }
        val remembered by commuteFlow.collectAsState(initial = null)
        val commuteMode = remembered?.mode
        val chooseMode: (TravelMode) -> Unit = { m -> scope.launch { TripCommuteMode.set(applicationContext, m) } }
        // FEAT-COMMUTE-MODE §3 (slice M1b; R29): during a trip the mode button and "Switch to
        // walking" change the running trip's mode. Pre-flight reruns as advice only (K1): its
        // findings show on the trip card and never stop, pause or end the trip.
        var modeWarnings by remember { mutableStateOf<List<PreflightFinding>>(emptyList()) }
        LaunchedEffect(tripActive) {
            if (!tripActive) {
                modeWarnings = emptyList()
                tripExpanded = false // the next trip starts collapsed
            }
        }
        val changeTripMode: (TravelMode) -> Unit = { m ->
            val smallest = trip?.let { it.armedRadiiM.minOrNull() ?: it.allRadiiM.minOrNull() } ?: RadiusPolicy.MIN_M
            runCatching { ctx.startService(TripService.changeModeIntent(ctx, m)) }.onFailure { CrashGuard.record(ctx, "changeTripMode", it) }
            modeWarnings = runCatching { Preflight.midTrip(Preflight.check(preflightInput(ctx, smallest, disclosed))) }
                .onFailure { CrashGuard.record(ctx, "midTripPreflight", it) }
                .getOrDefault(emptyList())
        }
        val tripModeSection: (@Composable () -> Unit)? = trip?.takeIf { tripActive }?.let { t ->
            {
                TripModeSection(mode = t.mode, warnings = modeWarnings, onChangeMode = changeTripMode)
                GuidanceCardSection(guide)
            }
        }
        // FEAT-ERRAND-TRIP §3 (slice E3): the errand plan, its sheets, and stops during a trip.
        val errand = remember { ErrandUiState() }
        val planContext = PlanContext(
            distanceToM = { lat, lon -> me?.let { Geo.distanceMeters(it.position, LatLng(lat, lon)) } },
            preflight = { smallest -> preflightInput(ctx, smallest, disclosed) },
            tones = alarmTones,
            alarmDefaults = alarmDefaults,
        )
        val errandSummary: (@Composable () -> Unit)? = trip?.takeIf { tripActive && it.errand }?.let { t ->
            { ErrandTripSummary(tripStopViews(t, me?.position)) { errand.sheet = ErrandSheet.TripStops } }
        }

        val sheetCover = remember { SheetCover() }.also { it.onShowCredits = { showCredits = true } }
        val lightMap = if (searchOpen) themeBarsLight() else skin?.isLight ?: true
        // Re-asserted on every composition: sheets and dialogs can reset the bar appearance (EVD-057).
        SideEffect { applyBarAppearance(window, lightMap) }

        val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                declined = false
                pendingAfterConsent?.invoke()
            } else {
                declined = true
                // Android stops showing the prompt after repeated denials (FEAT-LOCATION-CONSENT §7).
                permanentlyDenied = !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            pendingAfterConsent = null
        }

        fun withLocation(action: () -> Unit) {
            scope.launch {
                pendingAfterConsent = action
                if (consent.isInForce(ConsentKind.LOCATION_DISCLOSURE)) permissions.launch(locationPermissions()) else showDisclosure = true
            }
        }

        fun locateOnce(then: (LocationFixDto) -> Unit = {}) = scope.launch {
            locating = true
            val fix = try {
                findFix(location, ctx)
            } finally {
                locating = false
            }
            if (fix != null) {
                me = fix
                then(fix)
            } else {
                val result = snackbar.showSnackbar("Couldn't find your location. Is location on?", actionLabel = "Settings", duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }

        // A simulation is only for testing a trip: when the trip ends, stop it so "You" stops moving.
        LaunchedEffect(tripActive) {
            if (!tripActive && simulating) simulator.stop()
        }

        // The held fix goes stale when the user moves while a pin or the arm form is open (bug 7): the pin card's
        // distance, the preview and the trip's start all read it. With a fix already taken, refresh it quietly while
        // the app is on screen and a pin (or the form) is up, and once more as the form opens. No trip, no new prompt.
        val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
        val wantsFreshFix = !tripActive && me != null && (destination != null || arming)
        LaunchedEffect(wantsFreshFix) {
            if (!wantsFreshFix) return@LaunchedEffect
            while (true) {
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                    findFix(location, ctx)?.let { me = it }
                }
                delay(PIN_FIX_REFRESH_MS)
            }
        }

        // While a trip or a simulation runs, keep the "You" marker moving. The camera follows only
        // during a trip, and only until the user pans, so a new pin can be planned (EVD-077).
        LaunchedEffect(tripActive, simulating) {
            if (!tripActive && !simulating) return@LaunchedEffect
            following = tripActive
            // Cancellation (trip ended, composition left) is normal, not a crash: rethrow it.
            try {
                location.fixes(tripActive = false).collect { fix ->
                    me = fix
                    guidanceApp.feed.offer(fix)
                    // DIV-032: the guidance camera, else "You" and the next stop kept in view, moving only when needed.
                    if (tripActive && following) camera = TripCamera.request(fix.position, nextStopOf(trip), guide.follow(fix.position), force = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CrashGuard.record(ctx, "followFixes", e)
            }
        }

        // DIV-032 T5: "Start guidance" during a trip hands the camera to the guidance follow, even after a pan.
        LaunchedEffect(guide.state.running) { following = followAfterGuidance(guide.state.running, tripActive, following) }

        BackHandler(enabled = destination != null && !tripActive) { destination = null }

        // After a recreation (a fold or resize) the pin and its card are back but the held fix and the camera are not:
        // bring the pin into view, and take one fix, only once the disclosure is in force, so the card's distance and the
        // form's suggestion read the user's position again (bug 15). Nothing is asked; no trip, no new prompt.
        LaunchedEffect(Unit) { destination?.let { camera = CameraRequest.Reveal(it.lat, it.lon) } }
        LaunchedEffect(disclosed) {
            if (!disclosed || tripActive) return@LaunchedEffect
            if (me == null && destination != null) findFix(location, ctx)?.let { me = it }
        }

        // FEAT-GUIDED-TOUR: opt-in only. A trip, search, a pin or a dialog ends it; a request from Settings starts it.
        val tour = rememberTourState(
            blocked = tripActive || searchOpen || destination != null || showDisclosure || showCredits || arming || confirmEndFromNotification,
            tripActive = tripActive,
            requests = tourRequests,
            closeSearch = { searchOpen = false },
        )

        // A pin from a long-press or a search result. The pin card opens in the bottom slot: keep the pin above it.
        fun dropPin(at: LatLng, label: String) {
            searchOpen = false
            pinDrops++
            destination = at
            destinationLabel = label
            // A picked search result also zooms in once to street level (KC-286; never follows, KC-233).
            camera = CameraRequest.Reveal(at.lat, at.lon, minZoom = if (label == PIN_LABEL) null else PICKED_PLACE_ZOOM)
            if (!welcomeSeen) scope.launch { settings.setWelcomeSeen() }
        }

        // FEAT-ROUTE-PREVIEW §3: on a tap only, from the held fix or one fix taken after the disclosure (Law 3).
        val route = remember { RouteRunner(scope, routing, isCurrent = { destination == it }, onState = { routeState = it }, onFit = { camera = it }) }
        // B1: a new pin, the same pin dropped again, or a new mode drops the shown or pending preview.
        LaunchedEffect(destination, pinDrops, commuteMode) { route.reset() }
        // Bug 7: a preview made from where the user was no longer starts at "You" once the fix has moved on.
        LaunchedEffect(me?.position) { route.movedTo(me?.position) }
        fun previewRoute(to: LatLng) {
            val mode = (commuteMode ?: TravelMode.WALK).routeMode()
            me?.position?.let { route.run(it, to, mode) } ?: withLocation { locateOnce { route.run(it.position, to, mode) } }
        }

        val running = trip?.takeIf { tripActive }
        val formRings = RadiusPreview.rings.values.flatten()
        val circles = MapCircles.all(me?.position, me?.accuracyM, formRings, running)
        // UX-19 (KC-285): an open form's largest circle is framed, once per change, above the compact form.
        FitToFormCircles(formRings, formSheetReserveDp()) { camera = it }
        val overlays = mapOverlays(me?.position, running, errand, destination?.let { PickedPlace(it, destinationLabel) }, circles)
        // The trip and errand line (slices E5 and R1; ADR-0012): in the plan, and during any trip
        // from You through the stops still to visit. Along the roads in Walk, Cycle and Road once
        // the v1.1.0 disclosure is in force; straight in Rail, offline or on failure. No camera move.
        val runningTrip = trip?.takeIf { tripActive }
        val pathStops = when {
            runningTrip != null -> activeTripPathStops(runningTrip)
            !tripActive -> planPathStops(errand.plan)
            else -> emptyList()
        }
        val pathMode = (runningTrip?.mode ?: commuteMode ?: TravelMode.WALK).routeMode()
        val errandRoute = rememberErrandPath(routing, me?.position, pathStops, pathMode, routeConsent.allowed == true, tripActive)
        val errandPath = pathView(errandRoute, startsAtYou(errandRoute, pathStops), pathStops)
        // FEAT-LOCATION-CONSENT v1.1.0 §3: the new wording comes before the first route request.
        RouteConsentPrompt(routeConsent, wantsRoadRoute(pathStops, pathMode, me != null), otherDisclosureOpen = showDisclosure) { disclosed = true }
        // The previewed route, drawn while its pin is open (no trip running); it replaces the errand line.
        val routeLine = if (destination != null && !tripActive) RouteText.line(routeState) else emptyList()
        val locState = rememberLocationState(access, LocationStates.standing(declined || askedBefore, disclosed), locating, me, tripActive || simulating)
        val approxDismissed by settings.approxChipDismissed.collectAsState(initial = true)
        LaunchedEffect(locState) { if (locState != LocationState.APPROXIMATE_ONLY && approxDismissed) settings.setApproxChipDismissed(false) }
        val locateState = when {
            locating -> LocateState.SEARCHING
            locState == LocationState.NO_PERMISSION -> LocateState.DENIED
            tripActive -> if (following) LocateState.FOLLOWING else LocateState.RECENTRE
            else -> LocateState.IDLE
        }
        val slotKey: Any? = when {
            tripActive && errand.tripPlace != null -> "place"
            tripActive -> "trip"
            destination != null -> "pin"
            errand.plan.isNotEmpty() -> "plan"
            endSummary != null -> "summary"
            !welcomeSeen -> "welcome"
            !pinHintDone -> "hint"
            else -> null
        }

        // Search opens at the top, over the map: the field under the status bar, results below it.
        // During a trip (slice S1) it searches in the trip's mode, and a result is offered as a stop.
        SearchOverlayHost(
            open = searchOpen,
            hideContent = tour.showing,
            overlay = { tour.Overlay() },
            tourTargets = tour.targets,
            search = {
                ModeSearchPanel(
                    places = places,
                    mode = runningTrip?.mode ?: commuteMode,
                    onModeChange = if (runningTrip != null) changeTripMode else chooseMode,
                    bias = { searchBias(viewportCentre, me?.position) },
                    walkFrom = { me?.position },
                    onPick = { place ->
                        if (tripActive) {
                            searchOpen = false
                            errand.tripPlace = PickedPlace(place.position, place.name)
                            camera = CameraRequest.Reveal(place.position.lat, place.position.lon, minZoom = PICKED_PLACE_ZOOM)
                        } else {
                            dropPin(place.position, place.name)
                        }
                    },
                    onClose = { searchOpen = false },
                )
            },
        ) {
            if (style != null && mapError == null) {
                MapScreen(
                    onMapError = { e ->
                        CrashGuard.record(ctx, "map", e)
                        mapError = e
                    },
                    styleJson = style,
                    overlays = lineOverlays(routeLine, errandRoute.takeIf { errandPath != null && !guide.drawsLine }, RouteText.isRoad(routeState)) + guide.overlays.takeIf { guide.drawsLine }.orEmpty() + overlays,
                    camera = camera,
                    onCameraRequest = { camera = it },
                    onLongPress = { lat, lon ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!tripActive) {
                            dropPin(LatLng(lat, lon), PIN_LABEL)
                        } else {
                            // FEAT-ERRAND-TRIP §3: during a trip a long-press asks "Add stop here?".
                            errand.addHere = LatLng(lat, lon)
                        }
                    },
                    // Any pan hands the camera to the user; locate-me resumes following during a trip.
                    onUserPan = { following = false },
                    locate = locateState,
                    onLocateMe = {
                        when {
                            tripActive && !following -> {
                                following = true
                                me?.let { camera = TripCamera.request(it.position, nextStopOf(trip), guide.follow(it.position), force = true) }
                            }
                            tripActive -> following = false
                            else -> withLocation { locateOnce { camera = CameraRequest.Center(it.position.lat, it.position.lon, 15.0) } }
                        }
                    },
                    skins = MapSkins(
                        skins = catalog,
                        selectedSkin = skin?.id.orEmpty(),
                        onSelectSkin = { id -> scope.launch { settings.setSkin(id) } },
                        flat = flat,
                        onFlatChange = { f -> scope.launch { settings.setFlat(f) } },
                        showGrid = skin?.grid == true,
                    ),
                    modeButton = {
                        val running = trip?.takeIf { tripActive }
                        TravelModeButton(
                            mode = running?.mode ?: commuteMode,
                            onSelect = if (running != null) changeTripMode else chooseMode,
                            modifier = Modifier.tourTarget(TourKeys.MODE),
                        )
                    },
                    // Pinned at the top. Searching hands the camera to the user; locate-me resumes following (EVD-077).
                    searchBar = { m ->
                        MapSearchBar(
                            runningTrip?.mode ?: commuteMode,
                            onClick = {
                                searchOpen = true
                                following = false
                            },
                            modifier = m.tourTarget(TourKeys.SEARCH),
                        )
                    },
                    banner = guide.banner,
                    statusPill = { OfflineIndicator() },
                    onCameraIdle = { lat, lon -> viewportCentre = LatLng(lat, lon) },
                    onOpenSettings = onOpenSettings,
                    onShowCredits = { showCredits = true },
                    sheetCover = sheetCover,
                    slotKey = slotKey,
                    aboveSlot = {
                        SnackbarHost(snackbar)
                        LocationStateChip(
                            if (locState == LocationState.APPROXIMATE_ONLY && approxDismissed) LocationState.OK else locState,
                            onEnable = { withLocation { locateOnce() } },
                            onMakePrecise = { openPreflightFix(PreflightItem.PRECISION, ctx) { withLocation {} } },
                            onUpdate = if (tripActive) null else ({ withLocation { locateOnce() } }),
                            onNotNow = { scope.launch { settings.setApproxChipDismissed(true) } },
                        )
                    },
                    bottomSlot = {
                        when (slotKey) {
                            "trip" -> trip?.let { t ->
                                RunningTripSlot(
                                    t = t,
                                    me = me?.position,
                                    expanded = tripExpanded,
                                    onExpandedChange = { tripExpanded = it },
                                    modeSection = tripModeSection,
                                    errand = errandSummary,
                                    onEnd = {
                                        endTrip()
                                        simulator.stop()
                                    },
                                    onEditAlarms = if (AlarmEditText.editable(t).isEmpty()) null else ({ errand.sheet = ErrandSheet.EditAlarms }),
                                    developer = if (simulator.available) {
                                        {
                                            DeveloperSimulatorRow(
                                                simulating = simulating,
                                                onSimulate = { kmh -> simulateTrip(simulator, t, me?.position, kmh) },
                                                onStop = { simulator.stop() },
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                            "place" -> errand.tripPlace?.let { p ->
                                val away = me?.let { Geo.distanceMeters(it.position, p.position) }
                                TripPlaceCard(p, away, trip?.stops?.size ?: 0, onAddStop = errand::addTripPlace, onClose = { errand.tripPlace = null })
                            }
                            "pin" -> destination?.let { d ->
                                DestinationCard(
                                    label = destinationLabel,
                                    position = d,
                                    distanceM = me?.let { Geo.distanceMeters(it.position, d) },
                                    onShowDistance = { withLocation { locateOnce() } },
                                    onWakeMe = { arming = true },
                                    onRemove = { destination = null },
                                    planCount = errand.plan.size,
                                    onAddStop = {
                                        errand.addPin(d, destinationLabel.takeIf { it != PIN_LABEL }.orEmpty())
                                        destination = null
                                        camera = CameraRequest.Reveal(d.lat, d.lon)
                                    },
                                    // The first planning action asks once, inline (J1: never a wall).
                                    modeChooser = if (remembered != null && commuteMode == null) {
                                        { CommuteModeChooser(onSelect = chooseMode) }
                                    } else {
                                        null
                                    },
                                    route = { RoutePreviewSection(routeState) { previewRoute(d) } },
                                )
                            }
                            "plan" -> ChromeSurface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                                PlanSlotCard(count = errand.plan.size, onOpen = { errand.sheet = ErrandSheet.Plan }, onDiscard = { errand.clear() })
                            }
                            "summary" -> endSummary?.let { summary ->
                                ChromeSurface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                                    TripSummaryCard(summary, onClose = { scope.launch { TripSummaries.close(applicationContext) } })
                                }
                            }
                            "welcome" -> WelcomeCard(
                                onDismiss = { scope.launch { settings.setWelcomeSeen() } },
                                onTour = {
                                    scope.launch { settings.setWelcomeSeen() }
                                    tour.index = 0
                                },
                            )
                            "hint" -> PinHintCard { scope.launch { settings.setPinHintDone() } }
                            else -> Unit
                        }
                    },
                )
            } else {
                // Built outside MapLoadError's arguments: the location rule reads an *Error call as a message sink.
                val tripCardWithoutMap = unmappedTripCard(trip?.takeIf { tripActive }, me?.position, tripModeSection, errandSummary) { endTrip() }
                MapLoadError(
                    error = mapError ?: styleError,
                    onRetry = {
                        mapError = null
                        onRetryStyle()
                    },
                    tripCard = tripCardWithoutMap,
                )
            }
        }

        val dest = destination
        val destLabel = destinationLabel
        if (arming && dest != null && !tripActive) {
            FormModalSheet(onDismiss = { arming = false }, cover = sheetCover, mapLight = lightMap) {
                ArmTripSheet(
                    destinationLabel = destLabel,
                    context = ArmContext(
                        tripDistanceM = me?.let { Geo.distanceMeters(it.position, dest) },
                        preflight = { smallest -> preflightInput(ctx, smallest, disclosed) },
                        tones = alarmTones,
                        alarmDefaults = alarmDefaults,
                        previewAt = dest,
                    ),
                    initialMode = commuteMode,
                    onModeChange = chooseMode,
                    onStart = { mode, radii, contents, triggerModes ->
                        withLocation {
                            val failure = startTripService(
                                TripService.startIntent(ctx, dest.lat, dest.lon, destLabel, mode.name, radii.toDoubleArray(), contents, triggerModes),
                            )
                            if (failure == null) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                arming = false
                                destination = null
                                scope.launch { settings.setPinHintDone() }
                                camera = me?.let { TripCamera.fit(it.position, LatLng(dest.lat, dest.lon), force = true, settle = true) }
                                    ?: CameraRequest.Center(dest.lat, dest.lon, 12.0)
                            } else {
                                scope.launch {
                                    val r = snackbar.showSnackbar("Couldn't start the trip. Try again.", actionLabel = "Details", duration = SnackbarDuration.Long)
                                    if (r == SnackbarResult.ActionPerformed) snackbar.showSnackbar("${failure::class.java.simpleName}: ${failure.message}", duration = SnackbarDuration.Long)
                                }
                            }
                        }
                    },
                    onFix = { item -> openPreflightFix(item, ctx) { withLocation {} } },
                    onCancel = { arming = false },
                )
            }
        }

        ErrandSheets(
            state = errand,
            trip = trip?.takeIf { tripActive },
            me = me?.position,
            context = planContext,
            commuteMode = commuteMode,
            onModeChange = chooseMode,
            onStartPlan = { mode, stops ->
                withLocation {
                    val failure = startTripService(ErrandIntents.startPlan(ctx, mode, stops))
                    if (failure == null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        errand.clear()
                        scope.launch { settings.setPinHintDone() }
                        val first = stops.firstOrNull()?.position
                        val here = me?.position
                        camera = if (here != null && first != null) {
                            TripCamera.fit(here, first, force = true, settle = true)
                        } else {
                            CameraRequest.Fit(listOfNotNull(here?.let { it.lat to it.lon }) + stops.map { it.position.lat to it.position.lon }, settle = true)
                        }
                    } else {
                        scope.launch { snackbar.showSnackbar("Couldn't start the trip. Try again.", duration = SnackbarDuration.Long) }
                    }
                }
            },
            onFix = { item -> openPreflightFix(item, ctx) { withLocation {} } },
            sheetBars = { overMap -> if (overMap) SheetBarsOverMap(lightMap) else SheetBarsFollowTheme() },
            routing = routing,
            path = errandPath,
            cover = sheetCover,
        )

        // The disclosure gets its own full-screen window, so it is always on top, even over the
        // arm-trip sheet (STD-COMPLIANCE rule 2; EVD-057). Back or outside = "Not now".
        if (showDisclosure) {
            DisclosureHost(
                consent,
                routeConsent,
                scope,
                onDeclined = {
                    showDisclosure = false
                    pendingAfterConsent = null
                    declined = true
                    askedBefore = true
                },
                onAccepted = {
                    disclosed = true
                    showDisclosure = false
                },
                requestPermissions = { permissions.launch(locationPermissions()) },
            )
        }

        NotificationEndTripDialog(confirmEndFromNotification, tripActive, onClose = { confirmEndFromNotification = false }) {
            endTrip()
            simulator.stop()
        }

        if (showCredits) MapCreditsDialog { showCredits = false }
        if (permanentlyDenied) {
            LocationPermissionOffDialog(onClose = { permanentlyDenied = false }) {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:" + ctx.packageName)))
            }
        }
    }

    /** R26 inputs, read fresh on every start (AppActions.kt). */
    private fun preflightInput(ctx: Context, smallestRadiusM: Double, disclosed: Boolean): PreflightInput =
        preflightInputOf(ctx, access.current(), smallestRadiusM, disclosed)

    /** The commute mode once loaded; [mode] null means never chosen. */
    private data class RememberedMode(val mode: TravelMode?)

    companion object {
        const val DEFAULT_SKIN = "terrain-sepia"
        const val PIN_LABEL = "Dropped pin"

        /** How often the held fix is refreshed while a pin or the arm form is open (bug 7). */
        const val PIN_FIX_REFRESH_MS = 15_000L
    }
}
