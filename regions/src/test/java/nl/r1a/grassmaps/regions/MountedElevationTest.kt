package nl.r1a.grassmaps.regions

import kotlinx.coroutines.test.runTest
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.ElevationAccess
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class MountedElevationTest {
    private val point = GeoPoint(46.48, 30.73)
    private val elsewhere = ElevationAccess { Outcome.Success(null) }
    private val broken = ElevationAccess { Outcome.Failure(AppError.CorruptData) }
    private val here = ElevationAccess { Outcome.Success(42.0) }

    @Test
    fun aRegionThatIsNotTheFirstAnswersForItsOwnGround() =
        runTest {
            assertEquals(Outcome.Success(42.0), MountedElevation(listOf(elsewhere, here)).elevationMeters(point))
        }

    @Test
    fun anUnreadableRegionDoesNotHideTheHeightOfAnother() =
        runTest {
            assertEquals(Outcome.Success(42.0), MountedElevation(listOf(broken, here)).elevationMeters(point))
            assertEquals(
                Outcome.Failure(AppError.CorruptData),
                MountedElevation(listOf(broken, elsewhere)).elevationMeters(point),
            )
        }

    @Test
    fun groundOutsideEveryRegionHasNoHeight() =
        runTest {
            assertEquals(Outcome.Success(null), MountedElevation(listOf(elsewhere, elsewhere)).elevationMeters(point))
        }
}
