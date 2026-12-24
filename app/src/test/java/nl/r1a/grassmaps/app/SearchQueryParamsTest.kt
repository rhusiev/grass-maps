package nl.r1a.grassmaps.app

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** The screen always gives the local search command the map position it ranks by. */
class SearchQueryParamsTest {
    private val point = GeoPoint(49.8419, 24.0316)

    @Test
    fun withoutAMountedIndexTheRequestNamesNone() {
        val params =
            searchKeystrokeParams(
                query = "Львів",
                sequence = 3,
                index = null,
                limit = 5,
                position = point,
            )

        assertFalse("the command must choose the index, not the screen", params.containsKey("index"))
    }

    @Test
    fun theRequestCarriesTheMapPositionForOfflineRanking() {
        val params =
            searchKeystrokeParams(
                query = "Львів",
                sequence = 3,
                index = "lviv",
                limit = 5,
                position = point,
            )

        val position = params.getValue("position").jsonObject
        assertEquals(
            49.8419,
            position
                .getValue("lat")
                .jsonPrimitive.content
                .toDouble(),
            1e-9,
        )
        assertEquals(
            24.0316,
            position
                .getValue("lon")
                .jsonPrimitive.content
                .toDouble(),
            1e-9,
        )
    }

    @Test
    fun aMissingPositionIsLeftOut() {
        val params =
            searchKeystrokeParams(
                query = "Львів",
                sequence = 3,
                index = "lviv",
                limit = 5,
                position = null,
            )

        assertNull(params["position"])
    }

    @Test
    fun aSubmitKeepsTheKeystrokeRequestAndAddsTheStoreFlag() {
        val keystroke =
            searchKeystrokeParams(
                query = "Львів",
                sequence = 3,
                index = "lviv",
                limit = 5,
                position = point,
            )
        val submit =
            searchSubmitParams(
                query = "Львів",
                sequence = 3,
                index = "lviv",
                limit = 5,
                position = point,
            )

        assertEquals(keystroke.getValue("query"), submit.getValue("query"))
        assertEquals(keystroke.getValue("sequence"), submit.getValue("sequence"))
        assertEquals(keystroke.getValue("position"), submit.getValue("position"))
        assertEquals("true", submit.getValue("submit").jsonPrimitive.content)
        assertFalse(submit.containsKey("pick"))
    }

    @Test
    fun aPickCarriesItsTextAndStartsNoSearch() {
        val params =
            searchPickParams(
                query = "Кава на площі Ринок",
                index = "lviv",
                limit = 5,
                position = point,
            )

        assertEquals("Кава на площі Ринок", params.getValue("query").jsonPrimitive.content)
        assertEquals("true", params.getValue("pick").jsonPrimitive.content)
        assertFalse("a pick must not order a search", params.containsKey("sequence"))
        val position = params.getValue("position").jsonObject
        assertEquals(
            point.latitude,
            position
                .getValue("lat")
                .jsonPrimitive.content
                .toDouble(),
            1e-9,
        )
    }
}
