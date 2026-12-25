package nl.r1a.grassmaps.core.services

import org.junit.Assert.assertEquals
import org.junit.Test

class FixWallMillisTest {
    @Test
    fun aLiveFixIsNewOnAPhoneWithAWrongClock() {
        assertEquals(PHONE_CLOCK, fixWallMillis(fixElapsedMillis = 90_000, nowElapsedMillis = 90_000, nowWallMillis = PHONE_CLOCK))
    }

    @Test
    fun anOldFixKeepsItsAge() {
        assertEquals(PHONE_CLOCK - 40_000, fixWallMillis(fixElapsedMillis = 50_000, nowElapsedMillis = 90_000, nowWallMillis = PHONE_CLOCK))
    }

    @Test
    fun aFixIsNeverInTheFuture() {
        assertEquals(PHONE_CLOCK, fixWallMillis(fixElapsedMillis = 91_000, nowElapsedMillis = 90_000, nowWallMillis = PHONE_CLOCK))
    }

    private companion object {
        const val PHONE_CLOCK = 1_000_000_000L
    }
}
