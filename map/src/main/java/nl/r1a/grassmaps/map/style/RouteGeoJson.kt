package nl.r1a.grassmaps.map.style

import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.Route

/**
 * The route as one GeoJSON FeatureCollection with a single LineString, and one
 * point per end. Kept out of the Compose layer file so the encodings are
 * testable without a map engine.
 */
internal fun Route.toFeatureCollection(): String = listOf(geometry).toLineFeatureCollection()

/** Every line as its own LineString; the order is the draw order. */
internal fun List<List<GeoPoint>>.toLineFeatureCollection(): String =
    buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            for (line in this@toLineFeatureCollection) {
                addJsonObject {
                    put("type", "Feature")
                    putJsonObject("properties") {}
                    putJsonObject("geometry") {
                        put("type", "LineString")
                        putJsonArray("coordinates") {
                            for (point in line) {
                                addJsonArray {
                                    add(point.longitude)
                                    add(point.latitude)
                                }
                            }
                        }
                    }
                }
            }
        }
    }.toString()

/** Where one leg ends and the next begins. A route without stops is one leg and has none. */
internal fun Route.stopPoints(): List<GeoPoint> = segments.dropLast(1).mapNotNull { geometry.getOrNull(it.endIndex - 1) }

/** The ends or stops of a route as a GeoJSON FeatureCollection with one Point each. */
internal fun List<GeoPoint>.toPointFeatureCollection(): String =
    buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            for (point in this@toPointFeatureCollection) {
                addJsonObject {
                    put("type", "Feature")
                    putJsonObject("properties") {}
                    putJsonObject("geometry") {
                        put("type", "Point")
                        putJsonArray("coordinates") {
                            add(point.longitude)
                            add(point.latitude)
                        }
                    }
                }
            }
        }
    }.toString()
