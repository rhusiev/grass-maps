package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepTurnBackTest {
    @Test
    fun aUserWhoWalksBackFromADeadEndHasPassedItsStop() {
        val turnBack = StepTurnBack(listOf(OUT, OUT.reversed()))

        val answers = listOf(60.0, 20.0, 9.0, 17.9, 24.0).map { turnBack.isTurnedBack(0, it) }

        assertEquals(listOf(false, false, false, false, true), answers)
    }

    @Test
    fun aStopAtADeadEndIsPassedAsSoonAsItIsReached() {
        assertTrue(StepTurnBack(listOf(OUT, OUT.reversed())).isTurnedBack(0, 5.0))
    }

    @Test
    fun aUserWhoTurnsBackFarFromTheStopHasNotPassedIt() {
        val turnBack = StepTurnBack(listOf(OUT, OUT.reversed()))

        assertFalse(listOf(100.0, 40.0, 90.0).any { turnBack.isTurnedBack(0, it) })
    }

    @Test
    fun turningBackBeforeAnOrdinaryTurnKeepsTheTurn() {
        val corner = OUT.last()
        val turnBack = StepTurnBack(listOf(OUT, listOf(corner, GeoMath.offset(corner, 0.0, 100.0))))

        assertFalse(listOf(60.0, 5.0, 50.0).any { turnBack.isTurnedBack(0, it) })
    }

    @Test
    fun aNewStepForgetsHowCloseTheLastOneCame() {
        val turnBack = StepTurnBack(listOf(OUT, OUT.reversed(), OUT))
        turnBack.isTurnedBack(0, 2.0)

        assertFalse(turnBack.isTurnedBack(1, 90.0))
    }

    private companion object {
        val START = GeoPoint(49.84, 24.03)
        val OUT = listOf(START, GeoMath.offset(START, 90.0, 100.0))
    }
}
