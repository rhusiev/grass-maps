package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import kotlin.math.min

/**
 * Finds the moment a user turns back at the end of a step whose way on runs
 * over the same path, such as a stop at the end of a dead-end path.
 *
 * The core leaves a step when the user leaves its line. On the way back the
 * user stays on that line, so the core would count the distance to the stop up
 * again until the junction. All distances here are chosen, not measured.
 */
internal class StepTurnBack(
    private val steps: List<List<GeoPoint>>,
) {
    private var stepIndex = -1
    private var closestMeters = Double.MAX_VALUE

    /**
     * Whether the user has been at the end of step [index], now [toEndMeters]
     * before that end. Being close to it is enough: the way back starts there,
     * and a stop just visited must not come up again.
     */
    fun isTurnedBack(
        index: Int,
        toEndMeters: Double,
    ): Boolean {
        if (index != stepIndex) {
            stepIndex = index
            closestMeters = Double.MAX_VALUE
        }
        closestMeters = min(closestMeters, toEndMeters)
        val atEnd = toEndMeters <= AT_END_METERS
        val returning = closestMeters <= REACHED_METERS && toEndMeters - closestMeters >= RETURN_METERS
        return (atEnd || returning) && doublesBackAfter(index)
    }

    private fun doublesBackAfter(index: Int): Boolean {
        val step = steps.getOrNull(index) ?: return false
        val ahead = PolylineLocator(steps.drop(index + 1).flatten())
        val further = ahead.pointAt(RETURN_METERS) ?: return false
        val offset = PolylineLocator(step).locate(further)?.distanceMeters ?: return false
        return ahead.totalMeters() >= RETURN_METERS && offset <= SAME_PATH_METERS
    }

    private companion object {
        const val AT_END_METERS = 8.0
        const val REACHED_METERS = 30.0
        const val RETURN_METERS = 15.0
        const val SAME_PATH_METERS = 5.0
    }
}
