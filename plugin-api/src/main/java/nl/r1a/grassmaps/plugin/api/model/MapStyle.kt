package nl.r1a.grassmaps.plugin.api.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@JvmInline
value class StyleId(
    val value: String,
) {
    override fun toString(): String = value
}

@JvmInline
value class LayerId(
    val value: String,
) {
    override fun toString(): String = value
}

@JvmInline
value class SourceId(
    val value: String,
) {
    override fun toString(): String = value
}

/**
 * The logical map sources every style resolves against. The host maps each id
 * to a mounted file or a network source; a style names the id, never a path.
 */
object MapSourceIds {
    /** Low zooms, z0-z7, from the world archive. */
    val WORLD: SourceId = SourceId("world")

    /** The mounted region package, z8-z14. */
    val REGION: SourceId = SourceId("region")

    /** Contour lines, z9-z14. */
    val CONTOURS: SourceId = SourceId("contours")
}

/**
 * The credits the vector sources carry, as the HTML the map's attribution
 * overlay parses. The ODbL asks for the OpenStreetMap credit to be visible
 * with the map and to link to the copyright page. The online OSM raster
 * preset uses the same string, so the overlay shows the credit once. The contours derive from
 * Copernicus DEM GLO-30, whose licence sets the wording of the two texts below
 * (`ATTRIBUTION.md`). Natural Earth is public domain and needs none.
 */
object MapCredits {
    const val OPENSTREETMAP: String =
        "© <a href=\"https://www.openstreetmap.org/copyright\">OpenStreetMap</a> contributors"

    /** The notice for adapted Copernicus WorldDEM-30 data, word for word from its licence, Article 6(b). */
    const val COPERNICUS_DEM: String =
        "produced using Copernicus WorldDEM-30 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018 " +
            "provided under COPERNICUS by the European Union and ESA; all rights reserved"

    /** The sentence a legal notice must carry beside [COPERNICUS_DEM], word for word from Article 6(c). */
    const val COPERNICUS_LIABILITY: String =
        "The organisations in charge of the Copernicus programme by law or by delegation do not incur any liability " +
            "for any use of the Copernicus WorldDEM-30"

    /** The prefix every EOX credit starts with. The overlay keys its short form on it. */
    const val EOX_NAME: String = "EOxCloudless"

    /** EOX's required credit for the Sentinel-2 cloudless 2016 layer, word for word. */
    const val EOX_2016: String =
        "EOxCloudless <a href=\"https://cloudless.eox.at\">https://cloudless.eox.at</a> by EOX IT Services GmbH " +
            "(Contains modified Copernicus Sentinel data 2016 &amp; 2017)"

    /** EOX's required credit for the Sentinel-2 cloudless 2018 layer, word for word. */
    const val EOX_2018: String =
        "EOxCloudless <a href=\"https://cloudless.eox.at\">https://cloudless.eox.at</a> by EOX IT Services GmbH " +
            "(Contains modified Copernicus Sentinel data 2017 &amp; 2018)"

    /**
     * The MapLibre Native licence, word for word from its `LICENSE.md` (BSD
     * 2-Clause, as the `org.maplibre.gl` SDK POM declares). The engine draws no
     * logo since the app stopped emitting its mark, so this entry keeps the
     * copyright and conditions preserved in the app's legal-notice surface.
     */
    const val MAPLIBRE: String =
        "BSD 2-Clause License\n" +
            "\n" +
            "Copyright (c) 2021 MapLibre contributors\n" +
            "\n" +
            "Copyright (c) 2018-2021 MapTiler.com\n" +
            "\n" +
            "Copyright (c) 2014-2020 Mapbox\n" +
            "\n" +
            "Redistribution and use in source and binary forms, with or without\n" +
            "modification, are permitted provided that the following conditions are\n" +
            "met:\n" +
            "\n" +
            "* Redistributions of source code must retain the above copyright\n" +
            "  notice, this list of conditions and the following disclaimer.\n" +
            "* Redistributions in binary form must reproduce the above copyright\n" +
            "  notice, this list of conditions and the following disclaimer in\n" +
            "  the documentation and/or other materials provided with the\n" +
            "  distribution.\n" +
            "\n" +
            "THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS \"AS\n" +
            "IS\" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO,\n" +
            "THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR\n" +
            "PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR\n" +
            "CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,\n" +
            "EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,\n" +
            "PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR\n" +
            "PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF\n" +
            "LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING\n" +
            "NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS\n" +
            "SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE."
}

/**
 * How one [NoticeEntry] reaches the map's credit surfaces.
 *
 * [ALWAYS_SHORT] draws its short text in the collapsed line whenever the entry
 * is active, and its full text in the open card. [POPUP_ONLY] never draws in
 * the collapsed line; its full text is in the open card.
 */
enum class NoticePolicy {
    ALWAYS_SHORT,
    POPUP_ONLY,
}

/**
 * What makes one [NoticeEntry] active. Each value wires to one display state;
 * a source with no new display feature reuses a value, so the renderer needs
 * no per-source code.
 */
enum class NoticeActivation {
    /** The base map is always there. */
    ALWAYS,

    /** DEM-derived data is on the map (contours) or in the pack (downloads). */
    CONTOURS_RENDERED,

    /** A satellite raster layer is drawn. */
    SATELLITE_RASTER,
}

/** One declared notice: identity, how it surfaces, when it is active, its texts. */
data class NoticeEntry(
    val id: String,
    val policy: NoticePolicy,
    val activation: NoticeActivation,
    /** The collapsed-line segment; null for [NoticePolicy.POPUP_ONLY]. */
    val short: String?,
    /** The full verbatim licence text for the open card. */
    val full: String,
)

/**
 * Which registry activations are on; the renderer derives both surfaces from
 * this. [NoticeActivation.ALWAYS] is implied and need not be stored. The host
 * fills this from the drawn sources and layers (kinds and declared credits),
 * never from credit text.
 */
data class DisplaySnapshot(
    val activations: Set<NoticeActivation> = emptySet(),
) {
    /** Whether [activation] is on: [NoticeActivation.ALWAYS] always is. */
    fun isActive(activation: NoticeActivation): Boolean = activation == NoticeActivation.ALWAYS || activation in activations
}

/**
 * Every notice the app owes, declared once. A future source is one new row
 * here, plus one [NoticeActivation] value only when it brings a new display
 * feature. The renderer below reads only this table.
 */
val NOTICE_REGISTRY: List<NoticeEntry> =
    listOf(
        NoticeEntry(
            id = "osm",
            policy = NoticePolicy.ALWAYS_SHORT,
            activation = NoticeActivation.ALWAYS,
            short = "\u00A9 OpenStreetMap contributors",
            full = MapCredits.OPENSTREETMAP,
        ),
        NoticeEntry(
            id = "eox-2016",
            policy = NoticePolicy.ALWAYS_SHORT,
            activation = NoticeActivation.SATELLITE_RASTER,
            short = MapCredits.EOX_NAME,
            full = MapCredits.EOX_2016,
        ),
        NoticeEntry(
            id = "eox-2018",
            policy = NoticePolicy.ALWAYS_SHORT,
            activation = NoticeActivation.SATELLITE_RASTER,
            short = MapCredits.EOX_NAME,
            full = MapCredits.EOX_2018,
        ),
        NoticeEntry(
            id = "copernicus-dem",
            policy = NoticePolicy.POPUP_ONLY,
            activation = NoticeActivation.CONTOURS_RENDERED,
            short = null,
            full = MapCredits.COPERNICUS_DEM,
        ),
        NoticeEntry(
            id = "copernicus-liability",
            policy = NoticePolicy.POPUP_ONLY,
            activation = NoticeActivation.CONTOURS_RENDERED,
            short = null,
            full = MapCredits.COPERNICUS_LIABILITY,
        ),
        NoticeEntry(
            id = "maplibre",
            policy = NoticePolicy.POPUP_ONLY,
            activation = NoticeActivation.ALWAYS,
            short = null,
            full = MapCredits.MAPLIBRE,
        ),
    )

/** The registry rows active under [snapshot]. */
fun activeNotices(snapshot: DisplaySnapshot): List<NoticeEntry> = NOTICE_REGISTRY.filter { snapshot.isActive(it.activation) }

/**
 * The collapsed line: the short text of every active [NoticePolicy.ALWAYS_SHORT]
 * row, each once. Copernicus and MapLibre are [NoticePolicy.POPUP_ONLY], so the
 * line never names them.
 */
fun collapsedShorts(active: List<NoticeEntry>): List<String> =
    active.filter { it.policy == NoticePolicy.ALWAYS_SHORT }.mapNotNull { it.short }.distinct()

/**
 * The open card: every declared full text, whatever the map draws. The card is
 * the app's legal notice, so a layer switch never shortens it.
 */
fun popupNotices(): List<String> = NOTICE_REGISTRY.map { it.full }

enum class SourceKind {
    Vector,

    /** Vector tiles cut from a DEM (the contours): a vector source with a DEM licence. */
    DemVector,
    RasterDem,
}

/**
 * A source a style needs. The host resolves [id] to a loaded source.
 */
data class MapSource(
    val id: SourceId,
    val kind: SourceKind = SourceKind.Vector,
    val minZoom: Int = 0,
    val maxZoom: Int = 24,
    val attribution: String? = null,
)

/**
 * A base style document and the logical sources it needs. The document holds
 * version, glyphs, sprite and an empty layer list; layers arrive through
 * [nl.r1a.grassmaps.plugin.api.provider.MapLayerProvider].
 */
data class StyleSpec(
    val id: StyleId,
    val baseStyleJson: String,
    val sources: List<MapSource> = emptyList(),
)

enum class LayerType {
    Background,
    Fill,
    Line,
    Symbol,
    Circle,
    Raster,
    Hillshade,
}

/**
 * Fixed z-order groups. Layers draw in this order, and in declaration order
 * inside a group.
 *
 * [Underlay] is the one group below [Base], so a raster layer there draws under
 * every base-style layer, the opaque background included (T-0514). A raster
 * overlay sits in [Terrain]: above every base-style layer - fills, lines and
 * symbols - and below the contour, track, route, marker and label groups, so a
 * base style's own labels show through it rather than above it.
 */
enum class LayerSlot {
    Underlay,
    Base,
    Terrain,
    Overlays,
    Routes,
    Markers,
    Labels,
}

/**
 * The raster tile source a [LayerSpec] carries itself. Raster tiles are not a
 * mounted archive, so the layer owns the source instead of naming a logical
 * `world`/`region`/`contours` id (T-0512).
 *
 * [tiles] are MapLibre tile URL templates such as
 * `https://tile.openstreetmap.org/{z}/{x}/{y}.png`. [attributionHtml] is the
 * credit the map's attribution overlay shows; it is required for a source
 * whose licence asks for one. The engine fetches these URLs only through the
 * host's network gate (map module), not around it.
 *
 * An offline area (T-0513) sets [packFile] instead of [tiles]: the absolute
 * path of an installed `raster.pmtiles`. Exactly one of the two is set. The
 * engine reads the file and opens no socket for it.
 *
 * The source carries no transparency: a layer sets the `raster-opacity` paint
 * property instead, which is the style property the renderer applies (T-0514).
 */
data class RasterSourceSpec(
    val tiles: List<String> = emptyList(),
    val tileSize: Int = 256,
    val minZoom: Int = 0,
    val maxZoom: Int = 24,
    val attributionHtml: String? = null,
    val packFile: String? = null,
)

/**
 * One MapLibre style layer fragment. Values are style-spec JSON so a provider
 * stays free of map engine types; the host compiles them.
 *
 * A layer draws from [source], the mounted region or contour archive, from
 * [data], an inline GeoJSON `FeatureCollection`, or from [raster], a tile URL
 * template the layer brings itself. [data] exists for geometry a plugin
 * assembles itself, such as a route relation's member ways (T-0418); it is not
 * a second base source and is never written to disk. Exactly one of the three
 * is set. A layer with [data] must not name [sourceLayer]; only a raster layer
 * sets [raster].
 */
data class LayerSpec(
    val id: LayerId,
    val type: LayerType,
    val source: SourceId? = null,
    val sourceLayer: String? = null,
    val data: String? = null,
    val raster: RasterSourceSpec? = null,
    val minZoom: Float = 0f,
    val maxZoom: Float = 24f,
    val filter: JsonElement? = null,
    val paint: JsonObject = JsonObject(emptyMap()),
    val layout: JsonObject = JsonObject(emptyMap()),
)

data class SlottedLayer(
    val slot: LayerSlot,
    val spec: LayerSpec,
)

/**
 * A replacement for one style's layers. The base style is unchanged, so the
 * host updates layers in place.
 */
data class StyleDiff(
    val styleId: StyleId,
    val layers: List<SlottedLayer>,
)
