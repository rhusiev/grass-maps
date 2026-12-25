package nl.r1a.grassmaps.app

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Final blind review P1-1: the bottom bar and its chevron painted over the Layers
 * button. The rail that carries Layers now starts above the bar, and with the
 * one-thumb arc Layers centres over it.
 */
class MapLayersPlacementTest {
    @Test
    fun theRailAndTheScaleBarClearTheBottomBar() {
        val barTop = BAR_PADDING_DP - PROFILE_SWITCH_DROP_DP + MAP_BOTTOM_BAR_HEIGHT_DP

        for (arc in listOf(false, true)) {
            val insets = mapBottomInsets(arc)
            assertTrue("arc $arc: Layers at ${insets.layersDp} dp, bar top $barTop dp", insets.layersDp >= barTop + GAP_DP)
            assertTrue("arc $arc: scale bar at ${insets.scaleBarDp} dp, bar top $barTop dp", insets.scaleBarDp >= barTop + GAP_DP)
        }
    }

    private companion object {
        const val GAP_DP = 8
    }
}
