package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Intent
import android.os.Bundle
import androidx.core.content.IntentCompat
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopDetails
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId

/**
 * A plan's stops as intent extras, for the in-process service intents (FEAT-ERRAND-TRIP §4
 * `arm(plan)`, `addStop`, `editStop`). Each stop is one Bundle; the text never leaves the
 * device (Law 5). Reading is forgiving: anything missing or unreadable becomes a default that
 * still rings (an unknown trigger mode is RADIUS, never later; Law 2).
 */
internal object PlanExtras {
    private const val ID = "id"
    private const val NAME = "name"
    private const val LAT = "lat"
    private const val LON = "lon"
    private const val NOTE = "note"
    private const val ITEM_IDS = "itemIds"
    private const val ITEM_TEXTS = "itemTexts"
    private const val ITEM_CHECKED = "itemChecked"
    private const val ALARM_IDS = "alarmIds"
    private const val RADII = "radii"
    private const val NAMES = "alarmNames"
    private const val DESCRIPTIONS = "descriptions"
    private const val TONES = "tones"
    private const val VIBRATIONS = "vibrations"
    private const val TRIGGERS = "triggerModes"

    fun put(intent: Intent, key: String, stops: List<StopPlan>): Intent = intent.putParcelableArrayListExtra(key, ArrayList(stops.map { bundle(it) }))

    fun stops(intent: Intent, key: String): List<StopPlan> =
        IntentCompat.getParcelableArrayListExtra(intent, key, Bundle::class.java).orEmpty().mapNotNull { stop(it) }

    fun bundle(stop: StopPlan): Bundle = details(StopDetails(stop.name, stop.note, stop.items)).apply {
        putString(ID, stop.id.value)
        putDouble(LAT, stop.position.lat)
        putDouble(LON, stop.position.lon)
        putStringArray(ALARM_IDS, stop.alarms.map { it.id.value }.toTypedArray())
        putDoubleArray(RADII, stop.alarms.map { it.radiusM }.toDoubleArray())
        putStringArray(NAMES, stop.alarms.map { it.content.name.orEmpty() }.toTypedArray())
        putStringArray(DESCRIPTIONS, stop.alarms.map { it.content.description.orEmpty() }.toTypedArray())
        putStringArray(TONES, stop.alarms.map { it.content.tone?.encoded.orEmpty() }.toTypedArray())
        putStringArray(VIBRATIONS, stop.alarms.map { it.content.vibration.name }.toTypedArray())
        putStringArray(TRIGGERS, stop.alarms.map { it.triggerMode.name }.toTypedArray())
    }

    /** A stop's editable text (FEAT-ERRAND-TRIP `editStop`). */
    fun details(details: StopDetails): Bundle = Bundle().apply {
        putString(NAME, details.name)
        putString(NOTE, details.note)
        putStringArray(ITEM_IDS, details.items.map { it.id.value }.toTypedArray())
        putStringArray(ITEM_TEXTS, details.items.map { it.text }.toTypedArray())
        putBooleanArray(ITEM_CHECKED, details.items.map { it.checked }.toBooleanArray())
    }

    fun details(b: Bundle): StopDetails {
        val ids = b.getStringArray(ITEM_IDS).orEmpty()
        val texts = b.getStringArray(ITEM_TEXTS).orEmpty()
        val checked = b.getBooleanArray(ITEM_CHECKED) ?: BooleanArray(0)
        val items = ids.indices.map { i -> ChecklistItem(ItemId(ids[i]), texts.getOrNull(i).orEmpty(), checked.getOrNull(i) ?: false) }
        return StopDetails(b.getString(NAME), b.getString(NOTE), items)
    }

    /** One stop, or null without an id (it could not be referred to again). */
    fun stop(b: Bundle): StopPlan? {
        val id = b.getString(ID) ?: return null
        val details = details(b)
        val radii = b.getDoubleArray(RADII) ?: DoubleArray(0)
        val alarmIds = b.getStringArray(ALARM_IDS).orEmpty()
        val alarms = radii.indices.map { i ->
            AlarmPlan(
                id = AlarmId(alarmIds.getOrNull(i) ?: "$id-alarm-$i"),
                radiusM = radii[i],
                content = AlarmContent.of(
                    name = b.getStringArray(NAMES)?.getOrNull(i),
                    description = b.getStringArray(DESCRIPTIONS)?.getOrNull(i),
                    tone = ToneRef.parse(b.getStringArray(TONES)?.getOrNull(i)),
                    vibration = VibrationPatternId.parse(b.getStringArray(VIBRATIONS)?.getOrNull(i)),
                ),
                triggerMode = TripRecords.triggerMode(b.getStringArray(TRIGGERS)?.getOrNull(i)),
            )
        }
        return StopPlan(StopId(id), details.name, LatLng(b.getDouble(LAT), b.getDouble(LON)), alarms, details.note, details.items)
    }
}
