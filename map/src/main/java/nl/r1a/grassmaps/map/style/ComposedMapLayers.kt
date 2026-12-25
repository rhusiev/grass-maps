package nl.r1a.grassmaps.map.style

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import nl.r1a.grassmaps.map.MapHostState
import nl.r1a.grassmaps.map.MapTileSource
import nl.r1a.grassmaps.map.PuckAgeFormatter
import nl.r1a.grassmaps.map.PuckDisplay
import nl.r1a.grassmaps.map.PuckGeometry
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LayerSlot
import nl.r1a.grassmaps.plugin.api.model.LayerType
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.model.MapSourceIds
import nl.r1a.grassmaps.plugin.api.model.MapTrack
import nl.r1a.grassmaps.plugin.api.model.RegionOutline
import nl.r1a.grassmaps.plugin.api.model.RouteLineStyle
import nl.r1a.grassmaps.plugin.api.model.SourceId
import nl.r1a.grassmaps.plugin.api.provider.Route
import org.maplibre.compose.expressions.ast.Expression
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.textOffset
import org.maplibre.compose.expressions.value.BooleanValue
import org.maplibre.compose.expressions.value.ColorValue
import org.maplibre.compose.expressions.value.DpOffsetValue
import org.maplibre.compose.expressions.value.DpPaddingValue
import org.maplibre.compose.expressions.value.DpValue
import org.maplibre.compose.expressions.value.ExpressionValue
import org.maplibre.compose.expressions.value.FloatValue
import org.maplibre.compose.expressions.value.FormattedValue
import org.maplibre.compose.expressions.value.IconRotationAlignment
import org.maplibre.compose.expressions.value.ImageValue
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.expressions.value.ListValue
import org.maplibre.compose.expressions.value.StringValue
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.expressions.value.SymbolPlacement
import org.maplibre.compose.expressions.value.SymbolZOrder
import org.maplibre.compose.expressions.value.TextJustify
import org.maplibre.compose.expressions.value.TextRotationAlignment
import org.maplibre.compose.expressions.value.TextTransform
import org.maplibre.compose.expressions.value.TextUnitOffsetValue
import org.maplibre.compose.expressions.value.TextUnitValue
import org.maplibre.compose.expressions.value.VectorValue
import org.maplibre.compose.layers.BackgroundLayer
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.FillLayer
import org.maplibre.compose.layers.LayerDefaults
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.CustomVectorTileSourceOptions
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.GeoJsonSource
import org.maplibre.compose.sources.TileCoordinate
import org.maplibre.compose.sources.VectorSource
import org.maplibre.compose.sources.getBaseSource
import org.maplibre.compose.sources.rememberCustomVectorTileSource
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.compose.util.DpPadding
import org.maplibre.compose.util.MaplibreComposable

private const val TAG = "GrassMapsMap"

/**
 * Declares every composed style layer to the map. Layers draw slot by slot and
 * in declaration order inside each slot.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
internal fun ComposedMapLayers(session: MapHostState) {
    val styleReady = session.styleReady.value
    val owned = session.layers.value
    val labels = session.labels.value
    val compiled =
        remember(owned, labels) {
            owned.mapNotNull { layer ->
                try {
                    StyleLayerCompiler.compile(LabelStyle.apply(layer.spec, labels)) to layer.slot
                } catch (exception: StyleCompileException) {
                    Log.w(TAG, "Skipping ${layer.spec.id}: ${exception.message}")
                    null
                }
            }
        }
    val sources = rememberBaseSources(session)
    for (slot in LayerSlot.entries) {
        for ((layer, layerSlot) in compiled) {
            if (layerSlot != slot) continue
            key(layer.id, layer.data, layer.raster) {
                val source =
                    if (layer.data != null) {
                        rememberGeoJsonSource(GeoJsonData.JsonString(layer.data))
                    } else {
                        layer.source?.let { sources[it] }
                    }
                StyleLayerNode(layer, source)
            }
        }
        when (slot) {
            LayerSlot.Overlays -> {
                RegionHighlightSlot(session.regionHighlights.value)
                TrackLineSlot(session.tracks.value)
            }

            LayerSlot.Routes -> {
                RouteLayerSlot(session)
            }

            LayerSlot.Markers -> {
                MarkerLayerSlot(session, styleReady)
            }

            else -> {
                Unit
            }
        }
    }
}

/**
 * The installed regions' borders in the overlays slot, under the tracks: a soft
 * fill and a line. No regions draws nothing.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RegionHighlightSlot(regions: List<RegionOutline>) {
    if (regions.none { it.polygons.isNotEmpty() }) return
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(RegionHighlightGeoJson.featureCollection(regions)))
    FillLayer(
        id = RegionHighlightStyle.FILL_LAYER_ID,
        source = source,
        maxZoom = RegionHighlightStyle.MAX_ZOOM,
        color = const(RegionHighlightStyle.fillColour),
        opacity = const(RegionHighlightStyle.FILL_OPACITY),
    )
    LineLayer(
        id = RegionHighlightStyle.LINE_LAYER_ID,
        source = source,
        maxZoom = RegionHighlightStyle.MAX_ZOOM,
        color = const(RegionHighlightStyle.lineColour),
        opacity = const(1f),
        width = const(RegionHighlightStyle.lineWidth),
    )
}

/**
 * The stored tracks in the overlays slot, one line per track. The colour and
 * width come from each track's sidecar, so the layer draws the library and
 * never chooses a style of its own. A track with no segment of two points has
 * no line and is skipped.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun TrackLineSlot(tracks: List<MapTrack>) {
    for (track in tracks) {
        if (!TrackGeoJson.isDrawable(track)) continue
        val line = remember(track) { trackLine(track) }
        key(track.id) {
            TrackLineNode(track, line)
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun TrackLineNode(
    track: MapTrack,
    line: TrackLine,
) {
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(TrackGeoJson.featureCollection(track)))
    LineLayer(
        id = line.layerId,
        source = source,
        color = const(line.colour),
        opacity = const(1f),
        width = const(line.widthDp),
    )
}

/**
 * The route slot. Kept out of [ComposedMapLayers] so a new route re-runs only
 * this small composable, not every style layer.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RouteLayerSlot(session: MapHostState) {
    ApproachLine(session.approachLine.value, session.routeStyle.value)
    RouteLine(session.route.value, session.routeStyle.value)
}

/** The dotted way back to the line, in the route's colour, so the user sees where the line is when it is off screen. */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun ApproachLine(
    points: List<GeoPoint>,
    style: RouteLineStyle,
) {
    if (points.size < MIN_ROUTE_POINTS) return
    val data = remember(points) { listOf(points).toLineFeatureCollection() }
    LineLayer(
        id = ROUTE_APPROACH_LAYER_ID,
        source = rememberGeoJsonSource(GeoJsonData.JsonString(data)),
        color = const(RouteColourLines.routeColour(style.colour, ROUTE_COLOR)),
        opacity = const(1f),
        width = const(ROUTE_WIDTH_DP.dp),
        dasharray = remember { RouteColourLines.dotArray() },
        cap = const(LineCap.Round),
    )
}

/**
 * The marker slot. The camera and puck are per-frame state: reading them here
 * keeps every pan or puck frame from re-running the whole style layer tree.
 * The accuracy radius is bucketed by zoom and latitude, so a pan at a fixed
 * zoom keeps the puck layers out of recomposition.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun MarkerLayerSlot(
    session: MapHostState,
    styleReady: Boolean,
) {
    val puck = session.puck.value
    // Only the bucket reaches the layers, so only a bucket change recomposes
    // the slot: a pan at a fixed zoom changes the camera on every frame.
    val zoomBucket by remember(session) {
        session.camera.map { camera -> zoomBucketOf(camera.zoom) }.distinctUntilChanged()
    }.collectAsState(initial = remember(session) { zoomBucketOf(session.camera.value.zoom) })
    val latitudeBucket = ((puck?.fix?.position?.latitude ?: 0.0) * LATITUDE_BUCKET_STEPS).toInt()
    val accuracyRadius =
        remember(zoomBucket, latitudeBucket, puck?.fix?.accuracyMeters, puck?.showAccuracy) {
            if (puck?.showAccuracy == true) {
                PuckGeometry
                    .accuracyRadiusDp(
                        accuracyMeters = puck.fix.accuracyMeters,
                        latitude = puck.fix.position.latitude,
                        zoom = zoomBucket,
                    ).dp
            } else {
                0.dp
            }
        }
    key(session.styleGeneration.value, styleReady) {
        LocationPuckLayer(puck, accuracyRadius, session.ageLabel.value, session.dark.value)
    }
}

/**
 * The planned route as one GeoJSON line in the routes slot, over a darker edge
 * of its own colour and over the plan's other routes in grey, with a ring at its
 * start, one at each stop and a filled point at its end. The source is re-keyed when the route changes, matching the puck's
 * update pattern. This composable reads only [Route] and [RouteLineStyle],
 * never the camera, so a pan or a zoom does not re-run it.
 *
 * A style with runs draws the route layer's coloured, dashed and striped line
 * (T-0408): three layers over one FeatureCollection, built once per route or
 * style change. A style with no runs keeps the single-colour line as it was.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RouteLine(
    route: Route?,
    style: RouteLineStyle,
) {
    if (route == null || route.geometry.size < MIN_ROUTE_POINTS) return
    val colour = RouteColourLines.routeColour(style.colour, ROUTE_COLOR)
    val edge = lerp(colour, Color.Black, ROUTE_EDGE_SHADE)
    val alternatives = style.alternatives.filter { it.size >= MIN_ROUTE_POINTS }
    if (alternatives.isNotEmpty()) {
        val data = remember(alternatives) { alternatives.toLineFeatureCollection() }
        val source = rememberGeoJsonSource(GeoJsonData.JsonString(data))
        SolidRouteLine(ROUTE_ALTERNATIVES_EDGE_LAYER_ID, source, ALTERNATIVE_EDGE_COLOR, ROUTE_EDGE_WIDTH_DP)
        SolidRouteLine(ROUTE_ALTERNATIVES_LAYER_ID, source, ALTERNATIVE_COLOR, ROUTE_WIDTH_DP)
    }
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(remember(route) { route.toFeatureCollection() }))
    SolidRouteLine(ROUTE_EDGE_LAYER_ID, source, edge, ROUTE_EDGE_WIDTH_DP)
    if (style.isColoured) {
        ColouredRouteLine(route, style)
    } else {
        SolidRouteLine(ROUTE_LAYER_ID, source, colour, ROUTE_WIDTH_DP)
    }
    RouteArrows(route, edge)
    RouteEnd(route.geometry.first(), ROUTE_START_LAYER_ID, fill = Color.White, stroke = colour)
    val stops = remember(route) { route.stopPoints() }
    if (stops.isNotEmpty()) {
        RouteEnd(stops, ROUTE_STOPS_LAYER_ID, fill = Color.White, stroke = ROUTE_POINT_INK)
    }
    // Ink, as the pin on the route card: a dot in the route's color reads as the user's position.
    RouteEnd(route.geometry.last(), ROUTE_END_LAYER_ID, fill = ROUTE_POINT_INK, stroke = Color.White)
}

@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun SolidRouteLine(
    id: String,
    source: GeoJsonSource,
    colour: Color,
    widthDp: Int,
) {
    LineLayer(
        id = id,
        source = source,
        color = const(colour),
        opacity = const(1f),
        width = const(widthDp.dp),
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
}

/**
 * The route layer's coloured line: one source, three layers. The solid layer
 * also carries a striped run, whose ink is dashed over it, so the two patterns
 * do not need a layer each per colour.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun ColouredRouteLine(
    route: Route,
    style: RouteLineStyle,
) {
    val data = remember(route, style) { RouteColourLines.featureCollection(route, style) }
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(data))
    val colour = remember { RouteColourLines.colourExpression() }
    val dash = remember { RouteColourLines.dashArray(ROUTE_WIDTH_DP.toFloat()) }
    LineLayer(
        id = ROUTE_LAYER_ID,
        source = source,
        color = colour,
        opacity = const(1f),
        width = const(ROUTE_WIDTH_DP.dp),
        filter = StyleExpression.filter(RouteColourLines.solidFilter()),
    )
    LineLayer(
        id = ROUTE_DASHED_LAYER_ID,
        source = source,
        color = colour,
        opacity = const(1f),
        width = const(ROUTE_WIDTH_DP.dp),
        dasharray = dash,
        filter = StyleExpression.filter(RouteColourLines.dashedFilter()),
    )
    RouteColourLines.stripeColour(style.stripeColour)?.let { stripe ->
        LineLayer(
            id = ROUTE_STRIPED_LAYER_ID,
            source = source,
            color = const(stripe),
            opacity = const(1f),
            width = const(ROUTE_WIDTH_DP.dp),
            dasharray = dash,
            filter = StyleExpression.filter(RouteColourLines.stripedFilter()),
        )
    }
}

/**
 * One arrow per turn maneuver, drawn by the map as a symbol layer in the routes
 * slot. The arrows are a GeoJSON point source re-keyed with the route, never a
 * Compose overlay: a pan, a zoom or a puck frame does not redraw them.
 *
 * The `arrow` SDF sprite already in the style is the token. It is white with
 * the route colour as a 1.5 dp halo, 0.4 of its 31 dp cell, so it reads above
 * the 5 dp line without hiding it. Icon padding and the default collision rule
 * hide an arrow that would cover the next one; the route fixture spaces its
 * turns so every turn has its own arrow at the golden zooms.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RouteArrows(
    route: Route,
    halo: Color,
) {
    val arrows = remember(route) { route.turnArrows() }
    if (arrows.isEmpty()) return
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(arrows.toArrowFeatureCollection()))
    SymbolLayer(
        id = ROUTE_ARROW_LAYER_ID,
        source = source,
        placement = const(SymbolPlacement.Point),
        iconImage = const(ROUTE_ARROW_ICON).cast(),
        iconSize = const(ROUTE_ARROW_SIZE),
        iconColor = const(ROUTE_ARROW_COLOR),
        iconHaloColor = const(halo),
        iconHaloWidth = const(ROUTE_ARROW_HALO_DP.dp),
        iconRotate =
            StyleExpression
                .expression(
                    buildJsonArray {
                        add("get")
                        add(BEARING_PROPERTY)
                    },
                ).cast(),
        iconRotationAlignment = const(IconRotationAlignment.Map),
        iconAnchor = const(SymbolAnchor.Center),
        iconPadding =
            const(
                DpPadding(ROUTE_ARROW_PADDING_DP.dp, ROUTE_ARROW_PADDING_DP.dp, ROUTE_ARROW_PADDING_DP.dp, ROUTE_ARROW_PADDING_DP.dp),
            ),
        iconAllowOverlap = const(false),
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RouteEnd(
    point: GeoPoint,
    layerId: String,
    fill: Color,
    stroke: Color,
) = RouteEnd(listOf(point), layerId, fill, stroke)

@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun RouteEnd(
    points: List<GeoPoint>,
    layerId: String,
    fill: Color,
    stroke: Color,
) {
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(points.toPointFeatureCollection()))
    CircleLayer(
        id = layerId,
        source = source,
        radius = const(ROUTE_END_RADIUS_DP.dp),
        color = const(fill),
        strokeColor = const(stroke),
        strokeWidth = const(ROUTE_END_STROKE_DP.dp),
    )
}

/**
 * The own-position puck. It is a GeoJSON point source with four layers: an
 * accuracy circle when the fix is poor, a filled dot for a fresh fix with an
 * arrow beside it on the way the user is moving, and a grey ring with age text
 * above it for a stale one. The source is re-keyed each frame
 * while the puck animates, which is the pattern maplibre-compose 0.20 supports
 * for a moving feature.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun LocationPuckLayer(
    display: PuckDisplay?,
    accuracyRadius: Dp,
    ageLabel: PuckAgeFormatter,
    dark: Boolean,
) {
    if (display == null) return
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(display.fix.toFeatureCollection()))
    CircleLayer(
        id = ACCURACY_LAYER_ID,
        source = source,
        radius = const(accuracyRadius),
        color = const(if (display.showAccuracy) ACCURACY_COLOR else Color.Transparent),
        strokeColor = const(if (display.showAccuracy) ACCURACY_STROKE_COLOR else Color.Transparent),
        strokeWidth = const(if (display.showAccuracy) ACCURACY_STROKE_WIDTH_DP.dp else 0.dp),
    )
    CircleLayer(
        id = PUCK_LAYER_ID,
        source = source,
        radius = const(if (display.isStale) PUCK_STALE_RADIUS_DP.dp else PUCK_RADIUS_DP.dp),
        color = const(if (display.isStale) Color.Transparent else PUCK_COLOR),
        strokeColor = const(if (display.isStale) PUCK_STALE_COLOR else PUCK_STROKE_COLOR),
        strokeWidth = const(PUCK_STROKE_WIDTH_DP.dp),
    )
    display.courseDegrees?.let { course ->
        SymbolLayer(
            id = PUCK_COURSE_LAYER_ID,
            source = source,
            iconImage = const(ROUTE_ARROW_ICON).cast(),
            iconSize = const(PUCK_COURSE_SIZE),
            iconColor = const(PUCK_COLOR),
            iconHaloColor = const(PUCK_STROKE_COLOR),
            iconHaloWidth = const(ROUTE_ARROW_HALO_DP.dp),
            iconRotate = const(course.toFloat()),
            iconRotationAlignment = const(IconRotationAlignment.Map),
            // The offset turns with the icon, so the arrow stays ahead of the dot.
            iconOffset = const(DpOffset(0.dp, -PUCK_COURSE_OFFSET_DP.dp)),
            iconAllowOverlap = const(true),
            iconIgnorePlacement = const(true),
        )
    }
    SymbolLayer(
        id = PUCK_AGE_LAYER_ID,
        source = source,
        textField = const(if (display.isStale) ageLabel.format(display.ageMillis) else "").cast(),
        textFont = const(listOf(PUCK_FONT)),
        textSize = const(PUCK_AGE_TEXT_SIZE.sp),
        textAnchor = const(SymbolAnchor.Bottom),
        textOffset = textOffset(0.em, PUCK_AGE_OFFSET_EM.em),
        textColor = const(if (dark) PUCK_AGE_HALO_COLOR else PUCK_AGE_TEXT_COLOR),
        textHaloColor = const(if (dark) PUCK_AGE_TEXT_COLOR else PUCK_AGE_HALO_COLOR),
        textHaloWidth = const(PUCK_AGE_HALO_WIDTH_DP.dp),
    )
}

private fun LocationFix.toFeatureCollection(): String =
    buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            addJsonObject {
                put("type", "Feature")
                putJsonObject("properties") {}
                putJsonObject("geometry") {
                    put("type", "Point")
                    putJsonArray("coordinates") {
                        add(position.longitude)
                        add(position.latitude)
                    }
                }
            }
        }
    }.toString()

private const val PUCK_LAYER_ID = "core.location.puck"
private const val PUCK_AGE_LAYER_ID = "core.location.puck.age"
private const val PUCK_COURSE_LAYER_ID = "core.location.puck.course"
private const val ACCURACY_LAYER_ID = "core.location.accuracy"

// The accuracy circle radius is derived from zoom and latitude. Bucketing both
// keeps a pan or a small move from recreating the puck layers every frame.
private const val ZOOM_BUCKET_STEPS = 10
private const val LATITUDE_BUCKET_STEPS = 100.0
private const val PUCK_FONT = "Noto Sans Regular"
private const val PUCK_RADIUS_DP = 7
private const val PUCK_STALE_RADIUS_DP = 9
private const val PUCK_STROKE_WIDTH_DP = 2
private const val PUCK_AGE_TEXT_SIZE = 11
private const val PUCK_AGE_HALO_WIDTH_DP = 2

// Lifts the text clear of the ring, whose radius is just under one line.
private const val PUCK_AGE_OFFSET_EM = -1.1
private const val PUCK_COURSE_SIZE = 0.45f

// In the icon's own cell, before PUCK_COURSE_SIZE scales it.
private const val PUCK_COURSE_OFFSET_DP = 34
private const val ACCURACY_STROKE_WIDTH_DP = 1
private val PUCK_COLOR = Color(0xFF1E88E5)
private val PUCK_STROKE_COLOR = Color.White
private val PUCK_STALE_COLOR = Color(0xFF9E9E9E)
private val PUCK_AGE_TEXT_COLOR = Color(0xFF424242)
private val PUCK_AGE_HALO_COLOR = Color.White
private val ACCURACY_COLOR = Color(0x221E88E5)
private val ACCURACY_STROKE_COLOR = Color(0x551E88E5)

private const val ROUTE_ALTERNATIVES_EDGE_LAYER_ID = "core.route.alternatives.edge"
private const val ROUTE_ALTERNATIVES_LAYER_ID = "core.route.alternatives"
private const val ROUTE_EDGE_LAYER_ID = "core.route.edge"
private const val ROUTE_LAYER_ID = "core.route.line"
private const val ROUTE_APPROACH_LAYER_ID = "core.route.approach"
private const val ROUTE_DASHED_LAYER_ID = "core.route.line.dashed"
private const val ROUTE_STRIPED_LAYER_ID = "core.route.line.striped"
private const val ROUTE_ARROW_LAYER_ID = "core.route.arrows"
private const val ROUTE_START_LAYER_ID = "core.route.start"
private const val ROUTE_STOPS_LAYER_ID = "core.route.stops"
private val ROUTE_POINT_INK = Color(0xFF202124)
private const val ROUTE_END_LAYER_ID = "core.route.end"
private const val ROUTE_WIDTH_DP = 5
private const val ROUTE_EDGE_WIDTH_DP = 8
private const val ROUTE_EDGE_SHADE = 0.35f
private const val ROUTE_END_RADIUS_DP = 6
private const val ROUTE_END_STROKE_DP = 2
private const val MIN_ROUTE_POINTS = 2
private const val ROUTE_ARROW_ICON = "arrow"
private const val ROUTE_ARROW_SIZE = 0.4f
private const val ROUTE_ARROW_HALO_DP = 1.5
private const val ROUTE_ARROW_PADDING_DP = 4
private val ROUTE_COLOR = Color(0xFF2E7D32)
private val ALTERNATIVE_COLOR = Color(0xFF9AA0AC)
private val ALTERNATIVE_EDGE_COLOR = Color(0xFF5F6672)
private val ROUTE_ARROW_COLOR = Color.White

/**
 * The three logical sources of T-0020, each resolved to one object: the base
 * style's source of that id, which the engine loads from a URI, or the app's
 * own tile source (T-0503). A source the app supplies is never also declared
 * in the base style, so one tile has one source and draws once.
 */
@Composable
@MaplibreComposable
private fun rememberBaseSources(session: MapHostState): Map<SourceId, VectorSource> {
    val declared = session.style.value.plan.app
    val app =
        buildMap {
            for (source in declared) {
                key(source.id) {
                    val options =
                        CustomVectorTileSourceOptions {
                            minZoom = source.minZoom
                            maxZoom = source.maxZoom
                        }
                    put(
                        source.id,
                        rememberCustomVectorTileSource(options) { coordinate ->
                            loadAppTile(source.tiles, coordinate)
                        },
                    )
                }
            }
        }
    val base =
        buildMap {
            for (id in LOGICAL_SOURCE_IDS) {
                getBaseSource<VectorSource>(id.value)?.let { put(id, it) }
            }
        }
    return buildMap {
        for (id in LOGICAL_SOURCE_IDS) {
            (app[id] ?: base[id])?.let { put(id, it) }
        }
    }
}

/** One tile from the app's source, read off the engine's thread. */
private suspend fun loadAppTile(
    tiles: MapTileSource,
    coordinate: TileCoordinate,
): ByteArray =
    withContext(Dispatchers.IO) {
        tiles.tile(coordinate.zoomLevel, coordinate.x, coordinate.y)
    } ?: ByteArray(0)

private val LOGICAL_SOURCE_IDS = listOf(MapSourceIds.WORLD, MapSourceIds.REGION, MapSourceIds.CONTOURS)

@Suppress("ktlint:standard:function-naming")
@Composable
@MaplibreComposable
private fun StyleLayerNode(
    layer: CompiledLayer,
    source: VectorSource?,
) {
    when (layer.type) {
        LayerType.Background -> {
            BackgroundLayer(
                id = layer.id,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                color = layer.expression<ColorValue>("background-color") ?: const(Color.Black),
            )
        }

        LayerType.Fill -> {
            if (source == null) return
            FillLayer(
                id = layer.id,
                source = source,
                sourceLayer = layer.sourceLayer,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                filter = layer.filter,
                color = layer.expression<ColorValue>("fill-color") ?: const(Color.Black),
                opacity = layer.expression<FloatValue>("fill-opacity") ?: const(1f),
            )
        }

        LayerType.Line -> {
            if (source == null) return
            LineLayer(
                id = layer.id,
                source = source,
                sourceLayer = layer.sourceLayer,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                filter = layer.filter,
                color = layer.expression<ColorValue>("line-color") ?: const(Color.Black),
                opacity = layer.expression<FloatValue>("line-opacity") ?: const(1f),
                dasharray = layer.expression<VectorValue<Number>>("line-dasharray"),
                width = layer.expression<DpValue>("line-width") ?: const(1.dp),
                gapWidth = layer.expression<DpValue>("line-gap-width") ?: const(0.dp),
                offset = layer.expression<DpValue>("line-offset") ?: const(0.dp),
                cap = layer.expression<LineCap>("line-cap") ?: const(LineCap.Butt),
                join = layer.expression<LineJoin>("line-join") ?: const(LineJoin.Miter),
            )
        }

        LayerType.Circle -> {
            if (source == null) return
            CircleLayer(
                id = layer.id,
                source = source,
                sourceLayer = layer.sourceLayer,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                filter = layer.filter,
                color = layer.expression<ColorValue>("circle-color") ?: const(Color.Black),
                radius = layer.expression<DpValue>("circle-radius") ?: const(5.dp),
                strokeColor =
                    layer.expression<ColorValue>("circle-stroke-color") ?: const(Color.Transparent),
                strokeWidth = layer.expression<DpValue>("circle-stroke-width") ?: const(0.dp),
            )
        }

        LayerType.Symbol -> {
            if (source == null) return
            SymbolLayer(
                id = layer.id,
                source = source,
                sourceLayer = layer.sourceLayer,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                filter = layer.filter,
                sortKey = layer.expression<FloatValue>("symbol-sort-key"),
                placement =
                    layer.expression<SymbolPlacement>("symbol-placement")
                        ?: const(SymbolPlacement.Point),
                spacing = layer.expression<DpValue>("symbol-spacing") ?: const(250.dp),
                zOrder =
                    layer.expression<SymbolZOrder>("symbol-z-order")
                        ?: const(SymbolZOrder.Auto),
                iconImage = layer.expression<ImageValue?>("icon-image"),
                iconColor = layer.expression<ColorValue>("icon-color") ?: const(Color.Black),
                iconHaloColor = layer.expression<ColorValue>("icon-halo-color") ?: const(Color.Transparent),
                iconHaloWidth = layer.expression<DpValue>("icon-halo-width") ?: const(0.dp),
                iconOpacity = layer.expression<FloatValue>("icon-opacity") ?: const(1f),
                iconSize = layer.expression<FloatValue>("icon-size") ?: const(1f),
                iconRotate = layer.expression<FloatValue>("icon-rotate") ?: const(0f),
                iconRotationAlignment =
                    layer.expression<IconRotationAlignment>("icon-rotation-alignment")
                        ?: const(IconRotationAlignment.Auto),
                iconAnchor = layer.expression<SymbolAnchor>("icon-anchor") ?: const(SymbolAnchor.Center),
                iconOffset =
                    layer.expression<DpOffsetValue>("icon-offset")
                        ?: const(DpOffset(0.dp, 0.dp)),
                iconAllowOverlap = layer.expression<BooleanValue>("icon-allow-overlap") ?: const(false),
                iconIgnorePlacement =
                    layer.expression<BooleanValue>("icon-ignore-placement") ?: const(false),
                iconPadding =
                    layer.expression<DpPaddingValue>("icon-padding")
                        ?: const(DpPadding(2.dp, 2.dp, 2.dp, 2.dp)),
                textField = layer.expression<FormattedValue?>("text-field") ?: const("").cast(),
                textFont =
                    layer.expression<ListValue<StringValue>>("text-font") ?: LayerDefaults.FontNames,
                textSize = layer.expression<TextUnitValue>("text-size") ?: const(1.em),
                textTransform =
                    layer.expression<TextTransform>("text-transform") ?: const(TextTransform.None),
                textLetterSpacing =
                    layer.expression<TextUnitValue>("text-letter-spacing") ?: const(0.em),
                textMaxWidth = layer.expression<TextUnitValue>("text-max-width") ?: const(10.em),
                textJustify =
                    layer.expression<TextJustify>("text-justify") ?: const(TextJustify.Center),
                textAnchor =
                    layer.expression<SymbolAnchor>("text-anchor") ?: const(SymbolAnchor.Center),
                textOffset =
                    layer.expression<TextUnitOffsetValue>("text-offset")
                        ?: textOffset(0.em, 0.em),
                textRadialOffset =
                    layer.expression<TextUnitValue>("text-radial-offset") ?: const(0.em),
                textRotationAlignment =
                    layer.expression<TextRotationAlignment>("text-rotation-alignment")
                        ?: const(TextRotationAlignment.Auto),
                textVariableAnchor = layer.expression<ListValue<SymbolAnchor>>("text-variable-anchor"),
                textPadding = layer.expression<DpValue>("text-padding") ?: const(2.dp),
                textColor = layer.expression<ColorValue>("text-color") ?: const(Color.Black),
                textHaloColor =
                    layer.expression<ColorValue>("text-halo-color") ?: const(Color.Transparent),
                textHaloWidth = layer.expression<DpValue>("text-halo-width") ?: const(0.dp),
            )
        }

        LayerType.Raster -> {
            val raster = layer.raster ?: return
            val packFile = raster.packFile
            val tileSource =
                if (packFile != null) {
                    rememberRasterTileSource(
                        uri = "pmtiles://file://$packFile",
                        tileSize = raster.tileSize,
                    )
                } else {
                    rememberRasterTileSource(
                        tiles = raster.tiles,
                        tileSize = raster.tileSize,
                    ) {
                        minZoom = raster.minZoom
                        maxZoom = raster.maxZoom
                        attributionHtml = raster.attributionHtml
                    }
                }
            RasterLayer(
                id = layer.id,
                source = tileSource,
                minZoom = layer.minZoom,
                maxZoom = layer.maxZoom,
                opacity = layer.expression<FloatValue>("raster-opacity") ?: const(1f),
            )
        }

        else -> {
            Unit
        }
    }
}

private inline fun <reified T : ExpressionValue?> CompiledLayer.expression(name: String): Expression<T>? = properties[name]?.cast()

private fun zoomBucketOf(zoom: Double): Double = (zoom * ZOOM_BUCKET_STEPS).toInt() / ZOOM_BUCKET_STEPS.toDouble()
