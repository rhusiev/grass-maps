package nl.r1a.grassmaps.regions

import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.ElevationAccess
import nl.r1a.grassmaps.plugin.api.model.GeoPoint

/**
 * Terrain height from every mounted region. The first region that knows a
 * height at the point gives it. A region that cannot be read is passed over,
 * and its failure is the answer only when no other region has a height.
 */
class MountedElevation(
    private val regions: List<ElevationAccess>,
) : ElevationAccess {
    override suspend fun elevationMeters(position: GeoPoint): Outcome<Double?> {
        var failure: Outcome.Failure? = null
        for (region in regions) {
            when (val outcome = region.elevationMeters(position)) {
                is Outcome.Failure -> failure = failure ?: outcome
                is Outcome.Success -> if (outcome.value != null) return outcome
            }
        }
        return failure ?: Outcome.Success(null)
    }
}
