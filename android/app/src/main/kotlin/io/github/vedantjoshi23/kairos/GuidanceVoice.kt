package io.github.vedantjoshi23.kairos

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceVoice
import java.util.Locale

/*
 * The phone's voice for guidance (ADR-0013 point 8): on-device text to speech with navigation
 * guidance attributes, and transient ducking audio focus taken for each prompt and given back
 * when it ends, so music lowers for the prompt and comes back. An alarm still wins: the speaker
 * in front of this voice stops it the moment any alert rings and holds it mute (GuidanceSpeaker),
 * and the alarm's own sound never waits on guidance (Law 1).
 */

private val NAVIGATION_VOICE: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
    .build()

/** Audio focus for one prompt: [request] returns true if it was granted. */
interface AudioFocusPort {
    fun request(): Boolean

    fun abandon()
}

/** Speech that reports its end: [onDone] runs when the utterance finished, failed or was cut off. */
interface SpeechPort {
    val available: Boolean

    fun speak(text: String, onDone: () -> Unit)

    fun stop()
}

/** Takes ducking focus for each prompt ([AudioFocusPort.request]) and abandons it when the prompt ends or is stopped. */
class FocusedGuidanceVoice(private val focus: AudioFocusPort, private val speech: SpeechPort) : GuidanceVoice {
    private var held = false
    private var prompt = 0

    override val available: Boolean get() = speech.available

    override fun speak(text: String) {
        if (!held) held = focus.request()
        val mine = ++prompt
        speech.speak(text) { if (mine == prompt) release() }
    }

    override fun stop() {
        prompt++
        speech.stop()
        release()
    }

    private fun release() {
        if (held) focus.abandon()
        held = false
    }
}

/** `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` with the navigation guidance attributes. */
class AndroidAudioFocus(context: Context) : AudioFocusPort {
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(NAVIGATION_VOICE)
        .setOnAudioFocusChangeListener { }
        .build()

    override fun request(): Boolean = audio?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

    override fun abandon() {
        audio?.abandonAudioFocusRequest(request)
    }
}

/**
 * On-device text to speech (no network, no data leaves the phone). English (KC-076). It is
 * created on the first prompt and, until the engine is ready, holds the latest prompt. A phone
 * without English voice data is [available] false: guidance stays visual ("Voice unavailable").
 */
class AndroidSpeech(context: Context) : SpeechPort {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var missing = false
    private var pending: String? = null
    private var utterance = 0
    private var done: (() -> Unit)? = null

    override val available: Boolean get() = !missing

    override fun speak(text: String, onDone: () -> Unit) {
        done = onDone
        utterance++
        val tts = engine ?: TextToSpeech(app) { status -> onInit(status) }.also { engine = it }
        if (ready) say(tts, text) else pending = text
    }

    override fun stop() {
        pending = null
        done = null
        engine?.stop()
    }

    private fun say(tts: TextToSpeech, text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "$UTTERANCE$utterance")
    }

    private fun finish(id: String?) {
        // A prompt flushed by the next one reports its end after the next began: only the latest counts.
        main.post { if (id == "$UTTERANCE$utterance") done?.invoke() }
    }

    private fun onInit(status: Int) {
        val tts = engine
        val language = if (status == TextToSpeech.SUCCESS && tts != null) tts.setLanguage(Locale.US) else TextToSpeech.ERROR
        if (tts == null || language in UNUSABLE) {
            missing = true
            pending = null
            done?.invoke()
        } else {
            tts.setAudioAttributes(NAVIGATION_VOICE)
            tts.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) = finish(utteranceId)

                    @Deprecated("Deprecated in the framework", ReplaceWith("onError(utteranceId, -1)"))
                    override fun onError(utteranceId: String?) = finish(utteranceId)

                    override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
                },
            )
            ready = true
            pending?.let { say(tts, it) }
            pending = null
        }
    }

    private companion object {
        const val UTTERANCE = "kairos-guidance-"
        val UNUSABLE = setOf(TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED, TextToSpeech.ERROR)
    }
}

/** The app's guidance voice: text to speech, with ducking focus for each prompt. */
fun androidGuidanceVoice(context: Context): GuidanceVoice = FocusedGuidanceVoice(AndroidAudioFocus(context), AndroidSpeech(context))
