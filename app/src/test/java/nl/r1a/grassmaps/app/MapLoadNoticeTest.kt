package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugins.layers.panel.LAYERS_BUTTON_DP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Task pass 2026-12-04: a cold launch showed a blank map with no signal. The
 * map now says it is loading until a full frame, and says when no source can
 * draw it at all. It claims nothing it cannot know.
 */
class MapLoadNoticeTest {
    @Test
    fun aMapWithDataLoadsUntilItsFirstFullFrame() {
        assertEquals(MapLoadNotice.Loading, mapLoadNotice(hasMapData = true, drawn = false))
        assertNull("a drawn map needs no notice", mapLoadNotice(hasMapData = true, drawn = true))
    }

    @Test
    fun aMapWithNoSourceSaysSoEvenAfterAFrame() {
        assertEquals(MapLoadNotice.NoMapData, mapLoadNotice(hasMapData = false, drawn = false))
        assertEquals(MapLoadNotice.NoMapData, mapLoadNotice(hasMapData = false, drawn = true))
    }

    @Test
    fun theScreenEndsLoadingOnAFullFrameOrAnIdleEngine() {
        val source = File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt").readText()
        assertTrue(source.contains("(event is MapEvent.FrameRendered && event.full) || event is MapEvent.Idle"))
        assertTrue(source.contains("mapLoadNotice(bundle.sources.hasMapData, mapDrawn)"))
        assertTrue("a phone without a map gets the way to one", source.contains("onDownload = DownloadsScreenSession::show"))
        val card = source.substringAfter("loadNotice == MapLoadNotice.NoMapData) {").substringBefore("val noticesBottom")
        assertTrue("the card leaves the control rail free", card.contains("THUMB_ARC_WIDTH"))
        val placeholder = source.substringAfter("if (loaded == null) {").substringBefore("return")
        assertTrue("the style load shows the loading notice too", placeholder.contains("MapLoadNotice.Loading.text"))
    }

    @Test
    fun noticesSitAboveACentredLayersButton() {
        // The first device run drew "Loading the map…" over the centred Layers
        // button. On a build without a region the no-data notice would cover it
        // for good.
        val arc = mapBottomInsets(arc = true)
        assertTrue(
            "notices at ${arc.noticesDp} dp overlap Layers at ${arc.layersDp} dp",
            arc.noticesDp > arc.layersDp + LAYERS_BUTTON_DP,
        )
        assertEquals("Layers at the end leaves the centred stack alone", 0, mapBottomInsets(arc = false).noticesDp)
        val source = File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt").readText()
        assertTrue(source.contains("if (!navigationActive && !bottomSheetShown) bottomInsets.noticesDp.dp else 0.dp"))
        assertTrue(source.contains(".padding(bottom = noticesBottom)"))
    }

    @Test
    fun noticesSitAboveTheCreditLine() {
        // Round 2 N2: "Loading the map…" cut the OSM credit to "© OpenS" at
        // font 2.0. The credit reports its measured reach, so a larger font
        // or the opened credit card lifts the stack too. Rendered proof is the
        // emulator capture; this pins the wiring.
        val source = File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt").readText()
        assertTrue(source.contains("onCreditReach = { reach -> creditReachPx = reach }"))
        assertTrue(source.contains("creditLift + BANNER_STACK_GAP_DP.dp"))
    }

    @Test
    fun bothNoticesAreTranslated() {
        for (file in listOf("values", "values-uk")) {
            val xml = File("src/main/res/$file/strings.xml").readText()
            for (key in listOf("map_loading", "map_no_data")) {
                assertTrue("$file lacks $key", xml.contains("<string name=\"$key\">"))
            }
        }
    }
}
