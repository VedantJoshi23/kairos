package io.github.vedantjoshi23.kairos.feature.routing.domain

/**
 * The gate in front of the phone's voice. Guidance voice is not an alarm: the user may mute it,
 * and while any trip alert rings it is silent and prompts due then are dropped, never queued
 * (FEAT-TURN-BY-TURN §3; Laws 1 and 2).
 */
class GuidanceSpeaker(private val voice: GuidanceVoice) {
    var on: Boolean = true
        private set
    var ringing: Boolean = false
        private set

    /** True once a prompt found the phone without a voice. */
    var unavailable: Boolean = false
        private set

    fun say(text: String) {
        if (!on || ringing) return
        if (voice.available) voice.speak(text) else unavailable = true
    }

    fun setOn(value: Boolean) {
        on = value
        if (!value) voice.stop()
    }

    fun setRinging(value: Boolean) {
        ringing = value
        if (value) voice.stop()
    }

    fun silence() = voice.stop()
}
