package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceSpeaker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ADR-0013 point 8: ducking focus for each prompt, given back after it; an alarm cuts the voice and holds it mute. */
class GuidanceVoiceTest {
    private class FakeFocus(private val grant: Boolean = true) : AudioFocusPort {
        val log = mutableListOf<String>()

        override fun request(): Boolean {
            log += "request"
            return grant
        }

        override fun abandon() {
            log += "abandon"
        }
    }

    private class FakeSpeech : SpeechPort {
        override val available = true
        val spoken = mutableListOf<String>()
        var finish: (() -> Unit)? = null
        var stops = 0

        override fun speak(text: String, onDone: () -> Unit) {
            spoken += text
            finish = onDone
        }

        override fun stop() {
            stops++
        }
    }

    private val focus = FakeFocus()
    private val speech = FakeSpeech()
    private val speaker = GuidanceSpeaker(FocusedGuidanceVoice(focus, speech))

    @Test fun eachPromptTakesFocusAndGivesItBackWhenItEnds() {
        speaker.say("In 100 meters, turn left")
        assertEquals(listOf("request"), focus.log)
        speech.finish?.invoke()
        assertEquals(listOf("request", "abandon"), focus.log)
        speaker.say("Turn left")
        speech.finish?.invoke()
        assertEquals(listOf("request", "abandon", "request", "abandon"), focus.log)
        assertEquals(listOf("In 100 meters, turn left", "Turn left"), speech.spoken)
    }

    @Test fun aPromptThatFollowsAnotherKeepsTheFocusUntilTheLastEnds() {
        speaker.say("one")
        val first = speech.finish
        speaker.say("two")
        first?.invoke() // the flushed prompt reports its end late: it must not drop the focus under "two"
        assertEquals(listOf("request"), focus.log)
        speech.finish?.invoke()
        assertEquals(listOf("request", "abandon"), focus.log)
    }

    @Test fun anAlarmCutsTheVoiceAbandonsFocusAndHoldsItMute() {
        speaker.say("In 100 meters, turn left")
        speaker.setRinging(true)
        assertEquals(1, speech.stops)
        assertEquals(listOf("request", "abandon"), focus.log, "the alarm's own sound is never competing with ours")
        speaker.say("Turn left")
        assertEquals(listOf("In 100 meters, turn left"), speech.spoken, "dropped, not queued")
        assertEquals(2, focus.log.size, "no focus is taken while it rings")
        speaker.setRinging(false)
        speaker.say("Arrive")
        assertTrue(speech.spoken.last() == "Arrive")
    }

    @Test fun focusDeniedStillSpeaksAndNeverAbandonsWhatItNeverHeld() {
        val denied = FakeFocus(grant = false)
        val s = GuidanceSpeaker(FocusedGuidanceVoice(denied, speech))
        s.say("Turn right")
        speech.finish?.invoke()
        assertEquals(listOf("request"), denied.log)
        assertEquals("Turn right", speech.spoken.last())
    }

    @Test fun muteByTheUserAbandonsFocus() {
        speaker.say("Turn left")
        speaker.setOn(false)
        assertEquals(listOf("request", "abandon"), focus.log)
    }
}
