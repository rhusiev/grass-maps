package nl.r1a.grassmaps.plugin.api.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The registry contract: each row declares identity, policy, activation and
 * texts; the renderer derives both surfaces from it. Every test below reads
 * [NOTICE_REGISTRY] itself, so a new row extends the matrix by appearing in
 * the table, with no renderer change.
 */
class NoticeRegistryTest {
    /** The declared rows: id, policy, activation. */
    @Test
    fun theRegistryDeclaresTheSixOwedNotices() {
        val rows = NOTICE_REGISTRY.map { Triple(it.id, it.policy, it.activation) }

        assertEquals(
            listOf(
                Triple("osm", NoticePolicy.ALWAYS_SHORT, NoticeActivation.ALWAYS),
                Triple("eox-2016", NoticePolicy.ALWAYS_SHORT, NoticeActivation.SATELLITE_RASTER),
                Triple("eox-2018", NoticePolicy.ALWAYS_SHORT, NoticeActivation.SATELLITE_RASTER),
                Triple("copernicus-dem", NoticePolicy.POPUP_ONLY, NoticeActivation.CONTOURS_RENDERED),
                Triple("copernicus-liability", NoticePolicy.POPUP_ONLY, NoticeActivation.CONTOURS_RENDERED),
                Triple("maplibre", NoticePolicy.POPUP_ONLY, NoticeActivation.ALWAYS),
            ),
            rows,
        )
    }

    /** Shape invariants every row holds, present and future. */
    @Test
    fun everyRowHasAVerbatimTextAndOnlyShortRowsHaveAShort() {
        for (entry in NOTICE_REGISTRY) {
            assertTrue("${entry.id} has no full text", entry.full.isNotBlank())
            if (entry.policy == NoticePolicy.ALWAYS_SHORT) {
                assertTrue("${entry.id} has no short text", !entry.short.isNullOrBlank())
            } else {
                assertEquals("${entry.id} must never draw a collapsed segment", null, entry.short)
            }
        }
    }

    /**
     * Collapsed matrix, one row per display state: each cell lists the
     * registry shorts the line draws. Copernicus and MapLibre never appear:
     * they are [NoticePolicy.POPUP_ONLY] in every state.
     */
    @Test
    fun theCollapsedLineFollowsPolicyAndActivation() {
        val states =
            listOf(
                "base map only" to DisplaySnapshot(contoursRendered = false, satelliteRaster = false),
                "contours on" to DisplaySnapshot(contoursRendered = true, satelliteRaster = false),
                "satellite on" to DisplaySnapshot(contoursRendered = false, satelliteRaster = true),
                "contours and satellite" to DisplaySnapshot(contoursRendered = true, satelliteRaster = true),
            )
        val shorts =
            mapOf(
                "osm" to "\u00A9 OpenStreetMap contributors",
                "eox-2016" to "EOxCloudless",
                "eox-2018" to "EOxCloudless",
            )
        val expected =
            mapOf(
                "base map only" to listOf("osm", "maplibre"),
                "contours on" to listOf("osm", "copernicus-dem", "copernicus-liability", "maplibre"),
                "satellite on" to listOf("osm", "eox-2016", "eox-2018", "maplibre"),
                "contours and satellite" to
                    listOf("osm", "eox-2016", "eox-2018", "copernicus-dem", "copernicus-liability", "maplibre"),
            )

        for ((name, snapshot) in states) {
            val active = activeNotices(snapshot)
            assertEquals(
                "$name activates the wrong rows",
                expected.getValue(name),
                active.map { it.id },
            )
            val wantShorts = active.filter { it.policy == NoticePolicy.ALWAYS_SHORT }.map { shorts.getValue(it.id) }.distinct()
            assertEquals(
                "$name draws the wrong collapsed segments",
                wantShorts,
                collapsedShorts(active),
            )
            assertTrue(
                "$name names Copernicus in the collapsed line",
                collapsedShorts(active).none { it.contains("Copernicus") },
            )
        }
    }

    /** The open card is the legal surface: every declared text, in every state. */
    @Test
    fun thePopupListsEveryDeclaredTextInEveryState() {
        val snapshots =
            listOf(
                DisplaySnapshot(contoursRendered = false, satelliteRaster = false),
                DisplaySnapshot(contoursRendered = true, satelliteRaster = false),
                DisplaySnapshot(contoursRendered = false, satelliteRaster = true),
                DisplaySnapshot(contoursRendered = true, satelliteRaster = true),
            )

        for (snapshot in snapshots) {
            assertEquals(
                "a layer switch shortened the legal notice",
                NOTICE_REGISTRY.map { it.full },
                popupNotices(),
            )
            assertTrue(
                "the Copernicus notice leaves the card when contours are off",
                popupNotices().any { it.contains("WorldDEM-30") },
            )
            assertTrue(
                "the liability sentence leaves the card",
                popupNotices().any { it.contains("do not incur any liability") },
            )
            assertTrue(
                "the MapLibre licence leaves the card",
                popupNotices().any { it.contains("MapLibre contributors") },
            )
        }
    }
}
