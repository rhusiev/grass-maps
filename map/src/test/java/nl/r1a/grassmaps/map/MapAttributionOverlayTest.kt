package nl.r1a.grassmaps.map

import nl.r1a.grassmaps.plugin.api.model.DisplaySnapshot
import nl.r1a.grassmaps.plugin.api.model.LayerId
import nl.r1a.grassmaps.plugin.api.model.LayerSpec
import nl.r1a.grassmaps.plugin.api.model.LayerType
import nl.r1a.grassmaps.plugin.api.model.MapCredits
import nl.r1a.grassmaps.plugin.api.model.MapSource
import nl.r1a.grassmaps.plugin.api.model.MapSourceIds
import nl.r1a.grassmaps.plugin.api.model.NOTICE_REGISTRY
import nl.r1a.grassmaps.plugin.api.model.NoticeActivation
import nl.r1a.grassmaps.plugin.api.model.RasterSourceSpec
import nl.r1a.grassmaps.plugin.api.model.SourceId
import nl.r1a.grassmaps.plugin.api.model.SourceKind
import nl.r1a.grassmaps.plugin.api.model.StyleId
import nl.r1a.grassmaps.plugin.api.model.StyleSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapAttributionOverlayTest {
    /**
     * The collapsed matrix over display states. Each row: the layers drawn and
     * the expected line. The line derives only from the typed snapshot and the
     * registry: Copernicus never appears; EOX appears only while a satellite
     * raster is drawn.
     */
    @Test
    fun theLineNamesOnlyTheActiveRegistryShorts() {
        val cases =
            listOf(
                Triple("base map only", listOf(BASE), listOf(OSM_SHORT)),
                Triple("contours on", listOf(BASE, CONTOURS), listOf(OSM_SHORT)),
                Triple("satellite on", listOf(BASE, raster(MapCredits.EOX_2018)), listOf(OSM_SHORT, "EOxCloudless")),
                Triple(
                    "contours and satellite",
                    listOf(BASE, CONTOURS, raster(MapCredits.EOX_2016)),
                    listOf(OSM_SHORT, "EOxCloudless"),
                ),
                Triple(
                    "the OSM raster tiles add no second segment",
                    listOf(BASE, raster(MapCredits.OPENSTREETMAP)),
                    listOf(OSM_SHORT),
                ),
                Triple("no layers yet", emptyList(), listOf(OSM_SHORT)),
            )

        for ((name, layers, expected) in cases) {
            val snapshot = displaySnapshot(loadedPlan(), layers)
            val line = lineCredits(snapshot)
            assertEquals(name, expected, line)
            assertEquals(name, expected.joinToString(" \u00B7 "), collapsedLabel(line))
            assertTrue("$name names Copernicus", line.none { it.contains("Copernicus") })
        }
    }

    @Test
    fun theLineNamesNoContoursWhenNoPackHasThem() {
        val snapshot = displaySnapshot(noContoursPlan(), listOf(BASE, CONTOURS))

        assertEquals(DisplaySnapshot(), snapshot)
        assertEquals(listOf(OSM_SHORT), lineCredits(snapshot))
    }

    @Test
    fun theLineHasNoSatelliteSegmentWhenNoRasterIsDrawn() {
        val snapshot = displaySnapshot(loadedPlan(), listOf(BASE))

        assertEquals(DisplaySnapshot(), snapshot)
        assertEquals(listOf(OSM_SHORT), lineCredits(snapshot))
    }

    /**
     * Contours activation follows the declared source kind, not the source id:
     * any id whose satisfied source is [SourceKind.DemVector] turns it on, and
     * the contours id with no pack behind it does not.
     */
    @Test
    fun contoursActivationFollowsTheSourceKindNotTheId() {
        val demId = SourceId("dem-lines")
        val drawn =
            displaySnapshot(
                SourcePlan(emptyMap(), emptyList(), mapOf(demId to SourceKind.DemVector)),
                listOf(LayerSpec(id = LayerId("dem"), type = LayerType.Line, source = demId)),
            )

        assertEquals(DisplaySnapshot(setOf(NoticeActivation.CONTOURS_RENDERED)), drawn)
    }

    @Test
    fun aVectorSourceDoesNotActivateContours() {
        val vectorOnly =
            displaySnapshot(
                loadedPlan(),
                listOf(LayerSpec(id = LayerId("roads"), type = LayerType.Line, source = MapSourceIds.REGION)),
            )

        assertEquals("a vector source is not DEM-derived", DisplaySnapshot(), vectorOnly)
    }

    /**
     * Satellite activation follows an exact registry full text, not a credit
     * substring: a raster naming EOxCloudless in its own words does not turn it
     * on, and the OSM raster (an ALWAYS row) never does.
     */
    @Test
    fun satelliteActivationMatchesARegistryFullExactly() {
        val exact = displaySnapshot(loadedPlan(), listOf(raster(MapCredits.EOX_2016)))

        assertEquals(DisplaySnapshot(setOf(NoticeActivation.SATELLITE_RASTER)), exact)
    }

    @Test
    fun aCreditSubstringDoesNotActivateSatellite() {
        val substringOnly = displaySnapshot(loadedPlan(), listOf(raster("EOxCloudless by someone else")))

        assertEquals("a substring is not a declared credit", DisplaySnapshot(), substringOnly)
    }

    @Test
    fun theOsmRasterDoesNotActivateSatellite() {
        val osmRaster = displaySnapshot(loadedPlan(), listOf(raster(MapCredits.OPENSTREETMAP)))

        assertEquals("the OSM raster is not satellite imagery", DisplaySnapshot(), osmRaster)
    }

    /** The derivation reads no credit text and no source id. */
    @Test
    fun activationDerivationUsesNoCreditSubstringOrSourceId() {
        val plan = File("src/main/java/nl/r1a/grassmaps/map/SourcePlan.kt").readText()

        assertTrue("the plan still keys on a credit name", !plan.contains("EOX_NAME"))
        assertTrue("the plan still keys on a source id", !plan.contains("MapSourceIds"))
    }

    @Test
    fun theOpenCardCarriesEveryDeclaredNoticeWhateverTheMapDraws() {
        val notices = NOTICE_REGISTRY.map { it.full }

        assertEquals("base map only", notices, cardTexts(emptyList()))
        assertEquals("the engine naming sources adds no duplicate", notices, cardTexts(ENGINE_NAMES_LOADED))
        assertEquals("a source of the user", notices + "Other tiles", cardTexts(listOf("Other tiles")))
    }

    /**
     * Round 12 P2-1: at font 2.0 the satellite segment ellipsised off the pill.
     * The collapsed line wraps instead, so both segments stay readable without
     * a tap. Round 13 left a P3 at 360 dp: two lines still ellipsised, so the
     * cap is three lines (round 14, cleared on the AVD at 360 dp/font 2.0).
     */
    @Test
    fun theCollapsedLineWrapsToThreeLines() {
        val overlay = File("src/main/java/nl/r1a/grassmaps/map/MapAttributionOverlay.kt").readText()
        val line = overlay.substringAfter("BasicText(")

        assertTrue("the satellite segment ellipsises again", line.contains("softWrap = true"))
        assertTrue("the pill is back to one line", overlay.contains("const val COLLAPSED_MAX_LINES = 3"))
    }

    @Test
    fun theOpenCardWrapsALongCredit() {
        // Round 7 J3: the Copernicus notice ended at "Space GmbH, pro". Wrapping is off by default in the library.
        val overlay = File("src/main/java/nl/r1a/grassmaps/map/MapAttributionOverlay.kt").readText()
        val card = overlay.substringAfter("AttributionLinks(").substringBefore("BasicText(")

        assertTrue("a long credit is cut", card.contains("breakWithinAttribution = true"))
    }

    @Test
    fun aLongOpenCardScrollsAboveItsClosingLine() {
        val overlay = File("src/main/java/nl/r1a/grassmaps/map/MapAttributionOverlay.kt").readText()
        val card = overlay.substringAfter("AttributionLinks(").substringBefore("BasicText(")

        assertTrue("the closing line does not keep its height", card.contains(".weight(1f, fill = false)"))
        assertTrue("nothing shows that more text lies below", card.contains(".scrollIndicator("))
        assertTrue("the scroll bar scrolls away", card.indexOf(".scrollIndicator(") < card.indexOf(".verticalScroll("))
    }

    @Test
    fun aMarkLiftedIntoTheWidgetsMovesDownToTheLimit() {
        // Round 10 P2: at font 2.0 a tall sheet lifted the credit into the widget pills.
        assertEquals("room to spare: no shift", 0, markShiftPx(parentHeightPx = 1000, heightPx = 300, topLimitPx = 200))
        assertEquals("the top sits exactly at the limit", 100, markShiftPx(parentHeightPx = 1000, heightPx = 900, topLimitPx = 200))
        assertEquals("no limit: no shift", 0, markShiftPx(parentHeightPx = 1000, heightPx = 1000, topLimitPx = 0))
    }

    private fun raster(credit: String) =
        LayerSpec(id = LayerId("raster"), type = LayerType.Raster, raster = RasterSourceSpec(attributionHtml = credit))

    private fun loadedPlan(): SourcePlan = planWithContours()

    private fun noContoursPlan(): SourcePlan =
        planSources(
            styleSpec(),
            resolver = { id -> "pmtiles://$id".takeIf { id != MapSourceIds.CONTOURS } },
            appTiles = emptyMap(),
        )

    private fun planWithContours(): SourcePlan = planSources(styleSpec(), resolver = { id -> "pmtiles://$id" }, appTiles = emptyMap())

    private fun styleSpec(): StyleSpec =
        StyleSpec(
            id = StyleId("test"),
            baseStyleJson = """{"version":8,"glyphs":"","layers":[]}""",
            sources =
                listOf(
                    MapSource(MapSourceIds.WORLD, attribution = MapCredits.OPENSTREETMAP),
                    MapSource(MapSourceIds.REGION, attribution = MapCredits.OPENSTREETMAP),
                    MapSource(MapSourceIds.CONTOURS, kind = SourceKind.DemVector, attribution = MapCredits.COPERNICUS_DEM),
                ),
        )

    private companion object {
        const val OSM_SHORT = "\u00A9 OpenStreetMap contributors"

        /** The engine names every loaded source, even one no layer reads. */
        val ENGINE_NAMES_LOADED: List<String> =
            listOf(
                MapCredits.OPENSTREETMAP,
                "Copernicus DEM GLO-30",
                MapCredits.COPERNICUS_DEM,
                MapCredits.EOX_2018,
            )
        val BASE = LayerSpec(id = LayerId("roads"), type = LayerType.Line, source = MapSourceIds.REGION)
        val CONTOURS = LayerSpec(id = LayerId("contours"), type = LayerType.Line, source = MapSourceIds.CONTOURS)
    }
}
