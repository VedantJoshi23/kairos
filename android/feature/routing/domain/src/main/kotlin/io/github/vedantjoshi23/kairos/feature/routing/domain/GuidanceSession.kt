package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceBanner
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.ManeuverIcon

/**
 * A followed route: the [engine], the stops it was asked for ([routeStops], leg i ends at
 * stop i) and what has been said. Pure and synchronous; the controller owns the clock, the
 * network and the voice.
 */
class GuidanceSession(route: GuidanceRoute, val routeStops: List<GuidanceStop>) {
    val engine = GuidanceEngine(route)
    private val steps = route.steps
    private val spoken = HashSet<Pair<Int, Int>>()
    private val arrivalSpoken = HashSet<Int>()

    /** The label of the stop the current leg ends at. */
    fun labelOf(leg: Int): String? = routeStops.getOrNull(leg)?.label

    /**
     * What is due to be said at [frame]: the nearest prompt now in range on the current step, and
     * "Arriving at …" once at the stop. Everything due is marked said, so a prompt that could not
     * be spoken (muted, an alarm ringing) is dropped and never comes back late.
     */
    fun due(frame: GuidanceFrame): List<String> = if (frame.arrived) arrivalDue(frame) else promptDue(frame)

    private fun arrivalDue(frame: GuidanceFrame): List<String> {
        val label = labelOf(frame.leg)
        return if (label != null && arrivalSpoken.add(frame.leg)) listOf(GuidanceText.arriving(label)) else emptyList()
    }

    private fun promptDue(frame: GuidanceFrame): List<String> {
        val prompts = steps.getOrNull(frame.stepIndex)?.voice.orEmpty()
        val due = prompts.indices.filter { prompts[it].atM + DUE_SLACK_M >= frame.remainingStepM && (frame.stepIndex to it) !in spoken }
        due.forEach { spoken += frame.stepIndex to it }
        return due.minByOrNull { prompts[it].atM }?.let { listOf(prompts[it].text) } ?: emptyList()
    }

    /** The banner for [frame]: the next maneuver, or the arrival at the stop. */
    fun banner(frame: GuidanceFrame): GuidanceBanner {
        val more = frame.leg < engine.legCount - 1
        val step = steps.getOrNull(frame.stepIndex)
        return when {
            frame.arrived -> GuidanceBanner(GuidanceText.ARRIVED_DISTANCE, GuidanceText.arriving(labelOf(frame.leg).orEmpty()), null, null, ManeuverIcon(0, arrival = true), more)
            step == null -> GuidanceBanner("", "", null, null, ManeuverIcon(0), more)
            else -> maneuverBanner(step, frame, more)
        }
    }

    private fun maneuverBanner(step: GuidanceStep, frame: GuidanceFrame, more: Boolean): GuidanceBanner {
        val upcoming = steps.getOrNull(frame.stepIndex + 1)?.takeIf { it.leg == step.leg }
        val shown = step.banners.filter { it.atM + DUE_SLACK_M >= frame.remainingStepM }.minByOrNull { it.atM } ?: step.banners.maxByOrNull { it.atM }
        val primary = shown?.primary ?: upcoming?.maneuver?.instruction ?: step.name
        val icon = iconOf(shown?.type ?: upcoming?.maneuver?.type, shown?.modifier ?: upcoming?.maneuver?.modifier)
        return GuidanceBanner(GuidanceText.distance(frame.remainingStepM), primary, shown?.secondary, thenText(frame.stepIndex), icon, more)
    }

    /** "Then …" when the maneuver after the next one comes soon after it (a short step between them). */
    private fun thenText(stepIndex: Int): String? {
        val between = steps.getOrNull(stepIndex + 1) ?: return null
        val after = steps.getOrNull(stepIndex + 2)
        val close = between.points.size >= 2 && RouteLine(between.points).lengthM <= THEN_WITHIN_M
        return if (after != null && after.leg == between.leg && close) "Then ${GuidanceText.lowerFirst(after.maneuver.instruction)}" else null
    }

    private companion object {
        const val THEN_WITHIN_M = 200.0

        /** A provider's distance along a step is rounded, so a prompt is due a little before its stated distance. */
        const val DUE_SLACK_M = 10.0
    }
}

/** The banner arrow for a maneuver's [type] and [modifier] (the answer's own names). */
internal fun iconOf(type: String?, modifier: String?): ManeuverIcon = when {
    type == "arrive" -> ManeuverIcon(0, arrival = true)
    else -> ManeuverIcon(
        when (modifier) {
            "uturn" -> 180
            "sharp right" -> 135
            "right" -> 90
            "slight right" -> 45
            "slight left" -> -45
            "left" -> -90
            "sharp left" -> -135
            else -> 0
        },
    )
}
