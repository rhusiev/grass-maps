package nl.r1a.grassmaps.map

import nl.r1a.grassmaps.plugin.api.model.DisplaySnapshot
import nl.r1a.grassmaps.plugin.api.model.LayerId
import nl.r1a.grassmaps.plugin.api.model.LayerSpec
import nl.r1a.grassmaps.plugin.api.model.LayerType
import nl.r1a.grassmaps.plugin.api.model.MapCredits
import nl.r1a.grassmaps.plugin.api.model.MapSourceIds
import nl.r1a.grassmaps.plugin.api.model.NOTICE_REGISTRY
import nl.r1a.grassmaps.plugin.api.model.RasterSourceSpec
import nl.r1a.grassmaps.plugin.api.model.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapAttributionOverlayTest {
    @Test
    fun anEngineCreditNamingOpenStreetMapCollapsesIntoTheOneEntry() {
        assertEquals(
            listOf(OSM_SHORT),
            lineCredits(
                DisplaySnapshot(contoursRendered = false, satelliteRaster = false),
                listOf("&copy; <a href=\"https://osm.org\">OpenStreetMap</a> contributors", "(c) openstreetmap"),
            ),
        )
    }

    @Test
    fun anEngineCreditNamingTheCopernicusDemOrGlo30NeverReachesTheLine() {
        val snapshots =
            listOf(
                DisplaySnapshot(contoursRendered = false, satelliteRaster = false),
                DisplaySnapshot(contoursRendered = true, satelliteRaster = true),
            )

        for (snapshot in snapshots) {
            assertEquals(
                "the engine naming a loaded contour archive adds a segment",
                lineCredits(snapshot, emptyList()),
                lineCredits(snapshot, listOf("Copernicus DEM GLO-30", "GLO-30 DEM", MapCredits.COPERNICUS_DEM)),
            )
        }
    }

    @Test
    fun aCreditThatOnlyNamesCopernicusDataIsNotTheDemCredit() {
        assertEquals(
            listOf(OSM_SHORT, "Contains Copernicus data"),
            lineCredits(
                DisplaySnapshot(contoursRendered = true, satelliteRaster = false),
                listOf("Contains Copernicus data"),
            ),
        )
    }

    @Test
    fun blankEngineCreditsAreDropped() {
        assertEquals(
            listOf(OSM_SHORT),
            lineCredits(DisplaySnapshot(contoursRendered = false, satelliteRaster = false), listOf(" ")),
        )
    }

    @Test
    fun theCollapsedLineStripsMarkupFromUndeclaredCredits() {
        assertEquals(
            "Tiles by Acme",
            collapsedLabel(
                lineCredits(
                    DisplaySnapshot(contoursRendered = false, satelliteRaster = false),
                    listOf("Tiles by <a href=\"https://x.test\">Acme</a>"),
                ).drop(1),
            ),
        )
    }

    /**
     * The collapsed matrix over display states. Each row: the layers drawn,
     * the engine credits naming loaded sources, the expected line. Copernicus
     * never appears; EOX appears only while satellite is drawn.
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
            val snapshot = displaySnapshot(LOADED, layers)
            val line = lineCredits(snapshot, ENGINE_NAMES_LOADED)
            assertEquals(name, expected, line)
            assertEquals(name, expected.joinToString(" \u00B7 "), collapsedLabel(line))
            assertTrue("$name names Copernicus", line.none { it.contains("Copernicus") })
        }
    }

    @Test
    fun theLineNamesNoContoursWhenNoPackHasThem() {
        val snapshot =
            displaySnapshot(mapOf(MapSourceIds.REGION to MapCredits.OPENSTREETMAP), listOf(BASE, CONTOURS))

        assertEquals(DisplaySnapshot(contoursRendered = false, satelliteRaster = false), snapshot)
        assertEquals(listOf(OSM_SHORT), lineCredits(snapshot, emptyList()))
    }

    @Test
    fun theLineDropsAnEoxCreditWhenSatelliteIsOff() {
        val snapshot = displaySnapshot(LOADED, listOf(BASE))

        assertEquals(
            "the engine still names the loaded raster source",
            listOf(OSM_SHORT),
            lineCredits(snapshot, listOf(MapCredits.EOX_2018)),
        )
    }

    @Test
    fun theOpenCardCarriesEveryDeclaredNoticeWhateverTheMapDraws() {
        val notices = NOTICE_REGISTRY.map { it.full }

        assertEquals("base map only", notices, cardTexts(emptyList()))
        assertEquals("the engine naming sources adds no duplicate", notices, cardTexts(ENGINE_NAMES_LOADED))
        assertEquals("a source of the user", notices + "Other tiles", cardTexts(listOf("Other tiles")))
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
    fun theSnapshotWiresContoursToTheirArchiveAndSatelliteToItsRaster() {
        val contours =
            displaySnapshot(
                mapOf(MapSourceIds.CONTOURS to MapCredits.COPERNICUS_DEM),
                listOf(LayerSpec(id = LayerId("contours"), type = LayerType.Line, source = MapSourceIds.CONTOURS)),
            )
        val noContours =
            displaySnapshot(
                mapOf(MapSourceIds.REGION to MapCredits.OPENSTREETMAP),
                listOf(LayerSpec(id = LayerId("contours"), type = LayerType.Line, source = MapSourceIds.CONTOURS)),
            )

        assertEquals(DisplaySnapshot(contoursRendered = true, satelliteRaster = false), contours)
        assertEquals("a contour layer with no pack behind it is not rendered", DisplaySnapshot(false, false), noContours)
    }

    private fun raster(credit: String) =
        LayerSpec(id = LayerId("raster"), type = LayerType.Raster, raster = RasterSourceSpec(attributionHtml = credit))

    @Test
    fun aMarkLiftedIntoTheWidgetsMovesDownToTheLimit() {
        // Round 10 P2: at font 2.0 a tall sheet lifted the credit into the widget pills.
        assertEquals("room to spare: no shift", 0, markShiftPx(parentHeightPx = 1000, heightPx = 300, topLimitPx = 200))
        assertEquals("the top sits exactly at the limit", 100, markShiftPx(parentHeightPx = 1000, heightPx = 900, topLimitPx = 200))
        assertEquals("no limit: no shift", 0, markShiftPx(parentHeightPx = 1000, heightPx = 1000, topLimitPx = 0))
    }

    private companion object {
        const val OSM_SHORT = "\u00A9 OpenStreetMap contributors"
        val LOADED: Map<SourceId, String> =
            mapOf(
                MapSourceIds.WORLD to MapCredits.OPENSTREETMAP,
                MapSourceIds.REGION to MapCredits.OPENSTREETMAP,
                MapSourceIds.CONTOURS to MapCredits.COPERNICUS_DEM,
            )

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
