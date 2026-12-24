package nl.r1a.grassmaps.core.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SatellitePreferenceTest {
    private val preference = SatellitePreference(handoverMillis = 10_000L)

    @Test
    fun theNetworkStandsInUntilTheFirstSatelliteFix() {
        assertTrue(preference.accepts(satellite = false, elapsedMillis = 0L))
        assertTrue(preference.accepts(satellite = true, elapsedMillis = 1_000L))
        assertFalse(preference.accepts(satellite = false, elapsedMillis = 1_500L))
    }

    @Test
    fun theNetworkTakesOverAfterSatellitesAreLost() {
        preference.accepts(satellite = true, elapsedMillis = 1_000L)

        assertFalse(preference.accepts(satellite = false, elapsedMillis = 11_000L))
        assertTrue(preference.accepts(satellite = false, elapsedMillis = 11_001L))
        assertTrue(preference.accepts(satellite = true, elapsedMillis = 12_000L))
        assertFalse(preference.accepts(satellite = false, elapsedMillis = 13_000L))
    }
}
