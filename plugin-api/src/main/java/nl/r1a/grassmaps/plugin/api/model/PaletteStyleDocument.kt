package nl.r1a.grassmaps.plugin.api.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * An authored style document (the Meadow and Trail styles), split into one
 * layer list and a light/dark palette pair. Every colour in the list is a
 * palette token, so both variants have the same layers, the same draw order and
 * the same cost. The base document carries only the version, glyphs and sprite,
 * so two documents with the same three values give byte-equal base styles and a
 * switch between them updates layers in place.
 *
 * Layers are split across the logical sources by zoom: `world` for z0-z7 and
 * `region` for z8-z14. The contour overlay is a separate plugin
 * (`plugins/contours`) so the layers panel can turn it off and on without
 * touching the base style.
 *
 * Symbol text and halo colours are palette values written as `rgb()` arrays.
 * The current text path renders a hex text colour with its green channel
 * zeroed, which turns light dark-theme labels magenta; the render-path fix is
 * reported separately, so the style data avoids the broken form.
 */
class PaletteStyleDocument private constructor(
    private val baseStyleJson: String,
    private val variantPalettes: Map<StyleId, JsonObject>,
    private val variantZoomOffsets: Map<StyleId, Float>,
    private val layers: List<JsonObject>,
) {
    /** The style JSON without layers; the same bytes for every variant. */
    fun baseStyle(): String = baseStyleJson

    /** The variant ids in the document order. */
    fun variants(): List<StyleId> = variantPalettes.keys.toList()

    /** The layers of [styleId] with palette tokens resolved, or none for an unknown id. */
    fun layersFor(styleId: StyleId): List<SlottedLayer> {
        val palette = variantPalettes[styleId] ?: return emptyList()
        val offset = variantZoomOffsets[styleId] ?: 0f
        val resolved = layers.mapNotNull { resolve(it, palette) as? JsonObject }
        val drawn = resolved.flatMap { splitBySource(it, offset) }
        val backgrounds = drawn.count { it.spec.type == LayerType.Background }
        // Below every region layer: the region's own land then hides the coarse shore.
        return drawn.take(backgrounds) + resolved.mapNotNull(::worldWaterUnderlay) + drawn.drop(backgrounds)
    }

    /**
     * The world overview's water past the zoom where the region source takes
     * over. Without it the sea outside the installed regions shows the land
     * background, cut off along the last region tile.
     */
    private fun worldWaterUnderlay(layer: JsonObject): SlottedLayer? {
        val type = layerType(layer)
        if (type != LayerType.Fill || layer.string("source-layer") != WATER_SOURCE_LAYER) return null
        if ((layer.number("minzoom") ?: 0f) > 0f) return null
        val id = layer.string("id") ?: return null
        return SlottedLayer(
            LayerSlot.Base,
            layer.toSpec(type, "${id}__underlay", MapSourceIds.WORLD, REGION_START_ZOOM, MAX_ZOOM),
        )
    }

    private fun splitBySource(
        layer: JsonObject,
        zoomOffset: Float,
    ): List<SlottedLayer> {
        val type = layerType(layer) ?: return emptyList()
        val id = layer.string("id") ?: return emptyList()
        if (type == LayerType.Background) {
            return listOf(
                SlottedLayer(
                    LayerSlot.Base,
                    layer.toSpec(type, id, null, 0f, MAX_ZOOM),
                ),
            )
        }
        val minZoom = shiftedMin(layer.number("minzoom") ?: 0f, zoomOffset)
        val maxZoom = shiftedMax(layer.number("maxzoom") ?: MAX_ZOOM, zoomOffset)
        val result = mutableListOf<SlottedLayer>()
        if (minZoom < REGION_START_ZOOM) {
            result +=
                SlottedLayer(
                    LayerSlot.Base,
                    layer.toSpec(
                        type = type,
                        id = "${id}__world",
                        source = MapSourceIds.WORLD,
                        minZoom = minZoom,
                        maxZoom = minOf(maxZoom, REGION_START_ZOOM),
                    ),
                )
        }
        if (maxZoom > REGION_START_ZOOM) {
            result +=
                SlottedLayer(
                    LayerSlot.Base,
                    layer.toSpec(
                        type = type,
                        id = "${id}__region",
                        source = MapSourceIds.REGION,
                        minZoom = maxOf(minZoom, REGION_START_ZOOM),
                        maxZoom = maxZoom,
                    ),
                )
        }
        return result
    }

    private fun shiftedMin(
        zoom: Float,
        offset: Float,
    ): Float = (zoom + offset).coerceAtLeast(0f)

    private fun shiftedMax(
        zoom: Float,
        offset: Float,
    ): Float = if (zoom >= MAX_ZOOM) MAX_ZOOM else (zoom + offset).coerceAtLeast(0f)

    private fun JsonObject.toSpec(
        type: LayerType,
        id: String,
        source: SourceId?,
        minZoom: Float,
        maxZoom: Float,
    ): LayerSpec =
        LayerSpec(
            id = LayerId(id),
            type = type,
            source = source,
            sourceLayer = string("source-layer"),
            minZoom = minZoom,
            maxZoom = maxZoom,
            filter = this["filter"],
            paint = this["paint"] as? JsonObject ?: JsonObject(emptyMap()),
            layout = this["layout"] as? JsonObject ?: JsonObject(emptyMap()),
        )

    companion object {
        private const val REGION_START_ZOOM = 8f
        private const val MAX_ZOOM = 24f
        private const val WATER_SOURCE_LAYER = "water"
        private const val TOKEN_PREFIX = "@"

        /** Parses an authored style document. */
        fun parse(json: String): PaletteStyleDocument {
            val root = Json.parseToJsonElement(json).jsonObject
            val base =
                buildJsonObject {
                    put("version", root["version"] ?: JsonPrimitive(8))
                    root["glyphs"]?.let { put("glyphs", it) }
                    root["sprite"]?.let { put("sprite", it) }
                    put("layers", JsonArray(emptyList()))
                }
            val palettes = root["palettes"]?.jsonObject ?: JsonObject(emptyMap())
            val styles = root["styles"]?.jsonObject ?: JsonObject(emptyMap())
            val zoomOffsets = root["zoomOffsets"]?.jsonObject ?: JsonObject(emptyMap())
            val resolved = linkedMapOf<StyleId, JsonObject>()
            val offsets = linkedMapOf<StyleId, Float>()
            for ((id, paletteName) in styles) {
                val name = (paletteName as? JsonPrimitive)?.contentOrNull ?: continue
                val palette = palettes[name]?.jsonObject ?: continue
                val styleId = StyleId(id)
                resolved[styleId] = palette
                offsets[styleId] = (zoomOffsets[id] as? JsonPrimitive)?.floatOrNull ?: 0f
            }
            val layers = (root["layers"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            return PaletteStyleDocument(
                baseStyleJson = base.toString(),
                variantPalettes = resolved,
                variantZoomOffsets = offsets,
                layers = layers,
            )
        }

        private fun resolve(
            element: JsonElement,
            palette: JsonObject,
        ): JsonElement =
            when (element) {
                is JsonObject -> {
                    JsonObject(element.mapValues { resolve(it.value, palette) })
                }

                is JsonArray -> {
                    JsonArray(element.map { resolve(it, palette) })
                }

                is JsonPrimitive -> {
                    val content = element.contentOrNull
                    if (content != null && content.startsWith(TOKEN_PREFIX)) {
                        palette[content.removePrefix(TOKEN_PREFIX)] ?: element
                    } else {
                        element
                    }
                }
            }

        /** The logical sources every authored style draws from. */
        val sources: List<MapSource> =
            listOf(
                MapSource(MapSourceIds.WORLD, minZoom = 0, maxZoom = 7, attribution = MapCredits.OPENSTREETMAP),
                MapSource(MapSourceIds.REGION, minZoom = 8, maxZoom = 14, attribution = MapCredits.OPENSTREETMAP),
                MapSource(
                    MapSourceIds.CONTOURS,
                    kind = SourceKind.DemVector,
                    minZoom = 9,
                    maxZoom = 14,
                    attribution = MapCredits.COPERNICUS_DEM,
                ),
            )
    }
}

private fun layerType(layer: JsonObject): LayerType? =
    when (layer.string("type")) {
        "background" -> LayerType.Background
        "fill" -> LayerType.Fill
        "line" -> LayerType.Line
        "symbol" -> LayerType.Symbol
        "circle" -> LayerType.Circle
        "raster" -> LayerType.Raster
        "hillshade" -> LayerType.Hillshade
        else -> null
    }

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.number(key: String): Float? = (this[key] as? JsonPrimitive)?.floatOrNull
