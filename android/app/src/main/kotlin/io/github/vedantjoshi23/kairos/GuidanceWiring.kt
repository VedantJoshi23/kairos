package io.github.vedantjoshi23.kairos

import android.content.Context
import android.media.AudioAttributes
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceController
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidancePort
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceVoice
import io.github.vedantjoshi23.kairos.feature.routing.platform.GatewayGuidancePort
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

/*
 * Turn-by-turn guidance in the composition root (slice N2; ADR-0013; FEAT-TURN-BY-TURN). BC7
 * guidance is built here from the gateway transport, the phone's voice and two signals from
 * the trip: whether a trip is running, and whether any alert rings. It reads no location (the
 * map's own in-use fixes are handed to it, Law 3) and nothing flows back into the trip: the
 * alarm path never waits on, or is changed by, guidance (Laws 1 and 2).
 */

/** A guidance port that sends nothing until the v1.1.0 disclosure is in force (FEAT-LOCATION-CONSENT v1.1.0 §3; Law 5). */
class GatedGuidancePort(private val inner: GuidancePort, private val allowed: () -> Boolean) : GuidancePort {
    override suspend fun guide(origin: LatLng, stops: List<LatLng>, profile: String): GuidanceAnswer =
        if (allowed()) inner.guide(origin, stops, profile) else GuidanceAnswer.Failed
}

/**
 * Wires [guidance] to the trip: the voice is silenced the moment any alert rings
 * ([alarmRinging]), and guidance ends when the trip does ([tripActive]). Both are one-way,
 * trip to guidance.
 */
fun wireGuidance(guidance: GuidanceApi, scope: CoroutineScope, alarmRinging: Flow<Boolean>, tripActive: Flow<Boolean>) {
    scope.launch { alarmRinging.distinctUntilChanged().collect { guidance.setAlarmRinging(it) } }
    scope.launch { tripActive.distinctUntilChanged().collect { if (!it) guidance.stopGuidance() } }
}

/** True while an alarm sound plays or any arrival alarm is ringing on the trip card. */
fun alarmRingingSignal(): Flow<Boolean> =
    combine(AlarmSound.ringing, TripService.status.map { it?.ringing?.isNotEmpty() == true }) { sound, card -> sound || card }

/** Builds the app's guidance on the main thread (state and voice live there); only the gateway call waits on the network. */
fun buildGuidance(transport: GatewayTransport, voice: GuidanceVoice, allowed: () -> Boolean): GuidanceApi {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val controller = GuidanceController(GatedGuidancePort(GatewayGuidancePort(transport), allowed), voice, scope) { SystemClock.elapsedRealtime() }
    wireGuidance(controller, scope, alarmRingingSignal(), TripService.active)
    return controller
}

/**
 * On-device text to speech (no network, no data leaves the phone). English (KC-076). It is
 * created on the first prompt and, until the engine is ready, holds the latest prompt. A phone
 * without English voice data is [available] false: guidance stays visual ("Voice unavailable").
 */
class AndroidGuidanceVoice(private val context: Context) : GuidanceVoice {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var missing = false
    private var pending: String? = null

    override val available: Boolean get() = !missing

    override fun speak(text: String) {
        val tts = engine ?: TextToSpeech(context.applicationContext) { status -> onInit(status) }.also { engine = it }
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE) else pending = text
    }

    override fun stop() {
        pending = null
        engine?.stop()
    }

    private fun onInit(status: Int) {
        val tts = engine
        val language = if (status == TextToSpeech.SUCCESS && tts != null) tts.setLanguage(Locale.US) else TextToSpeech.ERROR
        if (tts == null || language in UNUSABLE) {
            missing = true
        } else {
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            ready = true
            pending?.let { tts.speak(it, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE) }
            pending = null
        }
    }

    private companion object {
        const val UTTERANCE = "kairos-guidance"
        val UNUSABLE = setOf(TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED, TextToSpeech.ERROR)
    }
}
