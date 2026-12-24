package nl.r1a.grassmaps.core.services

/**
 * Keeps the network provider silent while satellite fixes arrive.
 *
 * The two providers disagree by tens of metres, so a mixed stream makes the
 * marker and the guidance jump between them. The network position is only a
 * stand-in: before the first satellite fix and after [handoverMillis] without one.
 */
internal class SatellitePreference(
    private val handoverMillis: Long = HANDOVER_MILLIS,
) {
    private var lastSatelliteMillis: Long? = null

    /** Whether to use a fix from [satellite] or network taken at [elapsedMillis] since boot. */
    fun accepts(
        satellite: Boolean,
        elapsedMillis: Long,
    ): Boolean {
        if (satellite) {
            lastSatelliteMillis = elapsedMillis
            return true
        }
        val last = lastSatelliteMillis ?: return true
        return elapsedMillis - last > handoverMillis
    }

    private companion object {
        /** The age at which the map marks a fix stale. */
        const val HANDOVER_MILLIS = 10_000L
    }
}
