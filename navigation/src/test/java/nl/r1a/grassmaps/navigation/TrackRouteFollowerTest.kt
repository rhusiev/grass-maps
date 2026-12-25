package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lines that meet themselves: the closest point of the line alone does not tell how far the user is. */
class TrackRouteFollowerTest {
    @Test
    fun aLoopStartsAtItsStartAndEndsAfterOneRound() {
        val loop = (0..120).map { GeoMath.offset(CENTER, it * 3.0, 200.0) }
        val line = PolylineLocator(loop)
        val walk = generateSequence(0.0) { it + 5.0 }.takeWhile { it < line.totalMeters() }.map { line.pointAt(it)!! }.toList()

        val readings = follow(loop, walk)

        assertEquals(line.totalMeters(), readings.first().remainingDistanceMeters!!, 1.0)
        assertEquals("only the last metres arrive", walk.size - 3, readings.indexOfFirst { it.arrived })
    }

    @Test
    fun noiseAtTheStartOfALoopDoesNotFinishIt() {
        val loop = (0..120).map { GeoMath.offset(CENTER, it * 3.0, 200.0) }
        val beforeTheStart = GeoMath.offset(CENTER, 357.0, 195.0)

        assertFalse(follow(loop, List(5) { beforeTheStart }).any { it.arrived })
    }

    @Test
    fun theWayThereAndBackCountsDownTwiceOverOnePath() {
        val there = (0..50).map { GeoMath.offset(CENTER, EAST, it * 10.0) }
        val line = there + there.reversed().drop(1)
        val locator = PolylineLocator(line)
        val alongs = generateSequence(0.0) { it + 7.0 }.takeWhile { it < 1_000.0 }.toList()

        val readings = follow(line, alongs.map { locator.pointAt(it)!! })

        alongs.zip(readings).forEach { (along, reading) ->
            assertEquals("at $along m", 1_000.0 - along, reading.remainingDistanceMeters!!, 15.0)
        }
    }

    @Test
    fun aShortcutContinuesOnTheLaterPartAndACrossingDoesNot() {
        // East 500 m, north 200 m, back west 500 m.
        val corner = GeoMath.offset(CENTER, EAST, 500.0)
        val far = GeoMath.offset(corner, NORTH, 200.0)
        val line = listOf(CENTER, corner, far, GeoMath.offset(far, WEST, 500.0))
        val out = (0..40).map { GeoMath.offset(CENTER, EAST, it * 5.0) }
        val across = (1..39).map { GeoMath.offset(out.last(), NORTH, it * 5.0) }

        val crossing = follow(line, out + across + (40..60).map { GeoMath.offset(out.last(), NORTH, it * 5.0) })
        assertEquals("a crossing keeps the progress", 1_000.0, crossing.last().remainingDistanceMeters!!, 40.0)

        val west = (1..10).map { GeoMath.offset(across.last(), WEST, it * 5.0) }
        val shortcut = follow(line, out + across + west)
        assertEquals(150.0, shortcut.last().remainingDistanceMeters!!, 5.0)
    }

    @Test
    fun walkingTheLastMetresToTheStartOfALoopDoesNotFinishIt() {
        val loop = (0..120).map { GeoMath.offset(CENTER, it * 3.0, 200.0) }
        val line = PolylineLocator(loop)
        val fromTheCarPark = (0..20).map { line.pointAt(line.totalMeters() - 150.0 + it * 7.0)!! }

        assertFalse(follow(loop, fromTheCarPark).any { it.arrived })
    }

    @Test
    fun beforeTheLineIsReachedTheWayLeadsToItsStartAndNotToTheClosestPart() {
        val loop = (0..120).map { GeoMath.offset(CENTER, it * 3.0, 200.0) }
        val line = PolylineLocator(loop)
        val away = GeoMath.offset(CENTER, WEST, 260.0)

        val before = follow(loop, listOf(away)).single()
        assertTrue(before.startAhead)
        assertEquals(loop.first(), before.snappedPosition)
        assertEquals(GeoMath.distanceMeters(away, loop.first()), before.deviationMeters!!, 0.1)

        assertFalse("at the start", follow(loop, listOf(away, loop.first())).last().startAhead)
        val joinedLater = (0..6).map { line.pointAt(500.0 + it * 5.0)!! }
        assertFalse("joined on the way", follow(loop, listOf(away) + joinedLater).last().startAhead)
    }

    @Test
    fun settingOutTheWrongWayRoundALoopAndTurningBackDoesNotFinishIt() {
        val loop = (0..120).map { GeoMath.offset(CENTER, it * 3.0, 200.0) }
        val line = PolylineLocator(loop)
        val total = line.totalMeters()
        val wrongWay = (0..28).map { line.pointAt(total - it * 5.0)!! }
        val rightWay = (0..60).map { line.pointAt(it * 5.0)!! }

        val readings = follow(loop, listOf(loop.first()) + wrongWay + wrongWay.reversed() + rightWay)

        assertTrue("it says so on the way", readings[wrongWay.size].wrongWay)
        assertFalse("the start ends it", readings[2 * wrongWay.size].wrongWay)
        assertFalse(readings.any { it.arrived })
        assertEquals(total - 300.0, readings.last().remainingDistanceMeters!!, 10.0)
    }

    private fun follow(
        line: List<GeoPoint>,
        positions: List<GeoPoint>,
    ): List<FollowerSnapshot> {
        val route = Route(geometry = line, distanceMeters = PolylineLocator(line).totalMeters(), durationSeconds = 600.0)
        val handle = TrackRouteFollower().begin(route).valueOrFail()
        assertTrue(positions.isNotEmpty())
        return positions.mapIndexed { index, position ->
            handle.update(LocationFix(position = position, accuracyMeters = 5.0, timeMillis = index * 1_000L)).valueOrFail()
        }
    }

    private companion object {
        val CENTER = GeoPoint(49.84, 24.03)
        const val NORTH = 0.0
        const val EAST = 90.0
        const val WEST = 270.0
    }
}
