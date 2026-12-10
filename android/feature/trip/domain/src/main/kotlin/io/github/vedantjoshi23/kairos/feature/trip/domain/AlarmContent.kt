package io.github.vedantjoshi23.kairos.feature.trip.domain

/**
 * An opaque reference to an alarm tone (FEAT-ALARM-CUSTOMISATION §2, §6): a system alarm
 * tone URI or a bundled tone id. The domain never plays it; the platform adapter does,
 * with the R28 fallback (DOM-TRIP Invariant 16).
 */
sealed interface ToneRef {
    /** The stored form: `system:<uri>` or `bundled:<id>` (DISC-DATA-MODEL Alarm.toneRef). */
    val encoded: String

    data class System(val uri: String) : ToneRef {
        override val encoded: String get() = SYSTEM_PREFIX + uri

        /** A blank URI is what a "Silent" or "None" pick looks like. It is never played (R28). */
        val isSilent: Boolean get() = uri.isBlank()
    }

    data class Bundled(val tone: BundledTone) : ToneRef {
        override val encoded: String get() = BUNDLED_PREFIX + tone.id
    }

    companion object {
        const val SYSTEM_PREFIX = "system:"
        const val BUNDLED_PREFIX = "bundled:"

        /** The phone's default alarm sound (Settings.System.DEFAULT_ALARM_ALERT_URI). */
        const val SYSTEM_DEFAULT_ALARM_URI = "content://settings/system/alarm_alert"

        /** The always-present bundled fallback tone (R28). */
        val FALLBACK: ToneRef = Bundled(BundledTone.FALLBACK)

        /**
         * Parses a stored reference. Anything unreadable, unknown or silent is "no choice"
         * (null), so the resolution moves on to the next default and never to silence.
         */
        fun parse(encoded: String?): ToneRef? = when {
            encoded == null -> null
            encoded.startsWith(SYSTEM_PREFIX) -> encoded.removePrefix(SYSTEM_PREFIX).takeIf { it.isNotBlank() }?.let { System(it) }
            encoded.startsWith(BUNDLED_PREFIX) -> BundledTone.byId(encoded.removePrefix(BUNDLED_PREFIX))?.let { Bundled(it) }
            else -> null
        }
    }
}

/**
 * The tones shipped in the app: original, synthesised by `tools/gen_alarm_tones.py` (Law 11).
 * [LOCATION_LOST] is the fixed R3 tone and is never offered in a picker.
 */
enum class BundledTone(val id: String, val label: String, val selectable: Boolean) {
    KAIROS("kairos", "Kairos rise", selectable = true),
    BEACON("beacon", "Beacon", selectable = true),
    CHIME("chime", "Chime", selectable = true),
    LOCATION_LOST("lost", "Location lost", selectable = false),
    ;

    companion object {
        /** The fallback tone that every chain ends with (R28). */
        val FALLBACK: BundledTone = KAIROS

        /** What a picker may offer. There is no "None" or "Silent" entry (R28). */
        val choices: List<BundledTone> get() = entries.filter { it.selectable }

        fun byId(id: String): BundledTone? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Vibration patterns (FEAT-ALARM-CUSTOMISATION §3). Every pattern repeats from [REPEAT_INDEX]
 * until dismissal, and there is no "off" entry (Law 14; STD-ACCESSIBILITY rule 1).
 * [timingsMs] alternates off and on durations, starting with an off delay.
 */
enum class VibrationPatternId(val label: String, val description: String, val timingsMs: List<Long>) {
    STRONG_PULSE("Strong pulse", "Two pulses, then a long buzz, repeating", listOf(0, 800, 400, 800, 400, 1600, 800)),
    LONG_BUZZ("Long buzz", "A long, steady buzz with short breaks, repeating", listOf(0, 2000, 500)),
    HEARTBEAT("Heartbeat", "Two quick beats, then a pause, repeating", listOf(0, 200, 120, 200, 700)),
    ;

    companion object {
        /** The repeat index passed to the vibrator: the pattern loops from its first buzz. */
        const val REPEAT_INDEX = 1

        val DEFAULT: VibrationPatternId = STRONG_PULSE

        /** Unknown or missing names fall back to the default: vibration is never off. */
        fun parse(name: String?): VibrationPatternId = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * The user-set content of one alarm (FEAT-ALARM-CUSTOMISATION §3). Device-only: never
 * logged, never in TripBootRecord (Law 5; STD-CODE rule 5), so [toString] hides the text.
 */
data class AlarmContent(
    val name: String? = null,
    val description: String? = null,
    val tone: ToneRef? = null,
    val vibration: VibrationPatternId = VibrationPatternId.DEFAULT,
) {
    override fun toString(): String =
        "AlarmContent(name=${if (name == null) "default" else "set"}, description=${if (description == null) "none" else "set"}, " +
            "tone=${tone?.let { it::class.simpleName } ?: "default"}, vibration=$vibration)"

    companion object {
        const val NAME_MAX = 40
        const val DESCRIPTION_MAX = 140

        /** Trims and caps the text; blank text means "not set". */
        fun of(name: String?, description: String?, tone: ToneRef?, vibration: VibrationPatternId): AlarmContent = AlarmContent(
            name = name?.trim()?.take(NAME_MAX)?.ifBlank { null },
            description = description?.trim()?.take(DESCRIPTION_MAX)?.ifBlank { null },
            tone = tone?.takeUnless { it is ToneRef.System && it.isSilent },
            vibration = vibration,
        )

        /** "2 km alarm": the name used when none is set. */
        fun defaultName(radiusM: Double): String = "${DistanceFormat.radius(radiusM)} alarm"
    }
}

/** The app-wide defaults for new alarms (Settings › Alarms; DISC-DATA-MODEL Settings). */
data class AlarmDefaults(val tone: ToneRef? = null, val vibration: VibrationPatternId = VibrationPatternId.DEFAULT)

/**
 * What an arrival alert carries to the AlertPort (FEAT-ALARM-CUSTOMISATION §4): the text to
 * show and the alarm's own sound choices. The adapter resolves the tone and owns the fallback.
 */
data class AlarmRing(
    val name: String,
    val description: String?,
    val stopLabel: String,
    val radiusM: Double,
    val tone: ToneRef?,
    val vibration: VibrationPatternId,
) {
    /** "<alarm name> · <stop name>": the alarm screen title, notification title and TalkBack text. */
    val title: String get() = "$name · $stopLabel"

    override fun toString(): String = "AlarmRing(radiusM=$radiusM, vibration=$vibration)"

    companion object {
        fun of(alarm: Alarm, stopLabel: String): AlarmRing = AlarmRing(
            name = alarm.content.name ?: AlarmContent.defaultName(alarm.radiusM),
            description = alarm.content.description,
            stopLabel = stopLabel,
            radiusM = alarm.radiusM,
            tone = alarm.content.tone,
            vibration = alarm.content.vibration,
        )
    }
}

/** What to play for one ringing alert: tones to try in order, then the vibration. */
data class RingSpec(val tones: List<ToneRef>, val vibration: VibrationPatternId) {
    init {
        require(tones.isNotEmpty() && tones.last() == ToneRef.FALLBACK) { "every chain ends with the bundled fallback (R28)" }
    }
}

/** R28 and DOM-TRIP Invariant 16: which tone rings, and what it falls back to. */
object TonePolicy {
    /** The decision→ring budget for the fallback switch (FEAT-ARRIVAL-ALARM; STD-PERFORMANCE). */
    const val SWITCH_BUDGET_MS = 2_000L

    /** How long a chosen tone may take to prepare before the adapter gives up on it. */
    const val PREPARE_TIMEOUT_MS = 1_200L

    /** The alarm's tone, then the stop's default, then the app default, then the bundled fallback. */
    fun resolve(alarmTone: ToneRef?, stopDefault: ToneRef?, appDefault: ToneRef?): ToneRef =
        listOf(alarmTone, stopDefault, appDefault).firstOrNull { it != null && !(it is ToneRef.System && it.isSilent) } ?: ToneRef.FALLBACK

    /**
     * The ring for an alert. Arrival plays the resolved tone; location-lost (R3) and an
     * in-service interrupted alert (R25) keep fixed tones that the user cannot change, so
     * they stay distinguishable. Every chain ends with the bundled fallback. The stale-trip
     * prompt does not ring.
     */
    fun ringFor(kind: AlertKind, ring: AlarmRing?, stopDefault: ToneRef?, defaults: AlarmDefaults): RingSpec? = when (kind) {
        AlertKind.ARRIVAL -> RingSpec(
            chain(resolve(ring?.tone, stopDefault, defaults.tone)),
            ring?.vibration ?: defaults.vibration,
        )
        AlertKind.LOCATION_LOST -> RingSpec(chain(ToneRef.Bundled(BundledTone.LOCATION_LOST)), VibrationPatternId.STRONG_PULSE)
        AlertKind.TRIP_INTERRUPTED -> RingSpec(chain(ToneRef.System(ToneRef.SYSTEM_DEFAULT_ALARM_URI)), VibrationPatternId.STRONG_PULSE)
        AlertKind.STALE_TRIP_PROMPT -> null
    }

    private fun chain(first: ToneRef): List<ToneRef> = listOf(first, ToneRef.FALLBACK).distinct()
}
