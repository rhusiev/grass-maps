package nl.r1a.grassmaps.map

import nl.r1a.grassmaps.plugin.api.model.DisplaySnapshot
import nl.r1a.grassmaps.plugin.api.model.LayerSpec
import nl.r1a.grassmaps.plugin.api.model.LayerType
import nl.r1a.grassmaps.plugin.api.model.NOTICE_REGISTRY
import nl.r1a.grassmaps.plugin.api.model.NoticeActivation
import nl.r1a.grassmaps.plugin.api.model.SourceId
import nl.r1a.grassmaps.plugin.api.model.SourceKind
import nl.r1a.grassmaps.plugin.api.model.StyleSpec

/**
 * The tiles of one logical map source, supplied by the app instead of loaded
 * from a URL. Implementations are called from the engine's tile threads, so
 * they must be safe to call concurrently, and they may be cancelled.
 */
fun interface MapTileSource {
    /** The uncompressed MVT bytes of one tile; an empty array is an empty tile, null a failed one. */
    fun tile(
        zoom: Int,
        x: Long,
        y: Long,
    ): ByteArray?
}

/**
 * A declared style source the app supplies tiles for, with the style's zoom
 * range. Two plans are equal only when the tile source is the same object, so
 * a new source reloads the style and an unchanged one does not.
 */
internal data class AppSource(
    val id: SourceId,
    val minZoom: Int,
    val maxZoom: Int,
    val tiles: MapTileSource,
)

/**
 * How every source the style declares is satisfied: by a URI the engine loads,
 * or by tiles the app supplies (T-0503).
 *
 * [kinds] are the declared kinds of the sources this build has data for, by
 * source. The attribution overlay derives its typed activation facts from
 * these kinds and the drawn layers, never from credit text or source ids.
 *
 * A source the app supplies never also gets a URI. That is the one rule that
 * keeps a shared tile from being loaded twice under two source ids.
 */
internal data class SourcePlan(
    val uris: Map<SourceId, String>,
    val app: List<AppSource>,
    val kinds: Map<SourceId, SourceKind> = emptyMap(),
)

/**
 * Splits [spec]'s declared sources into [SourcePlan.uris] and [SourcePlan.app].
 * A declared source that has neither a URI nor app tiles is left out, so the
 * style may declare a source this build has no data for.
 */
internal fun planSources(
    spec: StyleSpec,
    resolver: (SourceId) -> String?,
    appTiles: Map<SourceId, MapTileSource>,
): SourcePlan {
    val uris = LinkedHashMap<SourceId, String>()
    val app = mutableListOf<AppSource>()
    val kinds = LinkedHashMap<SourceId, SourceKind>()
    for (source in spec.sources) {
        val tiles = appTiles[source.id]
        if (tiles != null) {
            app += AppSource(source.id, source.minZoom, source.maxZoom, tiles)
        } else {
            val uri = resolver(source.id) ?: continue
            uris[source.id] = uri
        }
        kinds[source.id] = source.kind
    }
    return SourcePlan(uris, app, kinds)
}

/**
 * Which registry activations are on, derived from typed facts only: a drawn
 * layer reading a source this build has data for ([SourcePlan.kinds]) whose
 * declared kind is [SourceKind.DemVector] turns on
 * [NoticeActivation.CONTOURS_RENDERED], and a drawn raster layer whose
 * declared attribution is exactly a [NOTICE_REGISTRY] full text for
 * [NoticeActivation.SATELLITE_RASTER] turns that activation on. No credit
 * substring and no source id decides anything, so a future source needs only
 * its registry row (and, for a new display feature, its activation value).
 * The OpenStreetMap credit needs no layer: its activation is
 * [NoticeActivation.ALWAYS]. A loaded source no layer reads, such as contours
 * that are switched off, is not on the map.
 */
internal fun displaySnapshot(
    plan: SourcePlan,
    layers: List<LayerSpec>,
): DisplaySnapshot {
    val satelliteFulls =
        NOTICE_REGISTRY
            .filter { it.activation == NoticeActivation.SATELLITE_RASTER }
            .map { it.full }
            .toSet()
    val activations = mutableSetOf<NoticeActivation>()
    if (layers.any { plan.kinds[it.source] == SourceKind.DemVector }) {
        activations += NoticeActivation.CONTOURS_RENDERED
    }
    if (
        layers.any { layer ->
            val attribution = layer.raster?.attributionHtml
            layer.type == LayerType.Raster && attribution != null && attribution in satelliteFulls
        }
    ) {
        activations += NoticeActivation.SATELLITE_RASTER
    }
    return DisplaySnapshot(activations)
}
