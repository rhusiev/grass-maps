package nl.r1a.grassmaps.app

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
        val placeholder = source.substringAfter("if (loaded == null) {").substringBefore("return")
        assertTrue("the style load shows the loading notice too", placeholder.contains("MapLoadNotice.Loading.text"))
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
