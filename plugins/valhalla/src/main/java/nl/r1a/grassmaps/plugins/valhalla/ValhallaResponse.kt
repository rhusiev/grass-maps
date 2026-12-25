package nl.r1a.grassmaps.plugins.valhalla

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteInstruction
import nl.r1a.grassmaps.plugin.api.provider.RouteSegment

/**
 * Reads the parts of a Valhalla `/route` response the shared model needs.
 * Distances arrive in kilometres because the request asks for that unit.
 */
internal object ValhallaResponse {
    private const val METRES_PER_KILOMETRE = 1_000.0

    private val STOP_TEXTS_EN =
        mapOf(
            "4" to "Your stop is ahead.",
            "5" to "Your stop is on the right.",
            "6" to "Your stop is on the left.",
        )
    private val STOP_TEXTS_UK =
        mapOf(
            "4" to "Проміжна точка попереду.",
            "5" to "Проміжна точка праворуч.",
            "6" to "Проміжна точка ліворуч.",
        )

    /** Shown on the way there, where Valhalla's own text already claims the arrival. */
    private const val DESTINATION_TYPE = "4"
    private const val DESTINATION_TEXT_EN = "Your destination is ahead."
    private const val DESTINATION_TEXT_UK = "Пункт призначення попереду."

    /** Reads a response whose texts were requested in [language], a Valhalla locale tag. */
    fun parse(
        raw: String,
        language: String = ValhallaRequest.DEFAULT_LANGUAGE,
    ): Outcome<List<Route>> {
        val root = parseObject(raw) ?: return Outcome.Failure(AppError.CorruptData)
        val trip = root.objectValue("trip") ?: return Outcome.Failure(AppError.CorruptData)
        val primary =
            when (val parsed = parseTrip(trip, raw, language)) {
                is Outcome.Success -> parsed.value
                is Outcome.Failure -> return parsed
            }
        val alternates =
            root.arrayValue("alternates").orEmpty().mapNotNull { element ->
                (element as? JsonObject)?.objectValue("trip")?.let { alternateTrip ->
                    (parseTrip(alternateTrip, null, language) as? Outcome.Success)?.value
                }
            }
        return Outcome.Success(listOf(primary) + alternates)
    }

    private fun parseTrip(
        trip: JsonObject,
        raw: String?,
        language: String,
    ): Outcome<Route> {
        val legs = trip.arrayValue("legs").orEmpty().filterIsInstance<JsonObject>()
        if (legs.isEmpty()) {
            return Outcome.Failure(AppError.CorruptData)
        }
        val summary = trip.objectValue("summary")
        val geometry = mutableListOf<GeoPoint>()
        val segments = mutableListOf<RouteSegment>()
        val instructions = mutableListOf<RouteInstruction>()
        var distanceMeters = 0.0
        var durationSeconds = 0.0
        var distanceAlongRouteMeters = 0.0

        val english = language == ValhallaRequest.DEFAULT_LANGUAGE
        val stopTexts = if (english) STOP_TEXTS_EN else STOP_TEXTS_UK
        val destinationText = if (english) DESTINATION_TEXT_EN else DESTINATION_TEXT_UK
        legs.forEachIndexed { legIndex, leg ->
            val legSummary = leg.objectValue("summary")
            val legDistance = (legSummary?.doubleValue("length") ?: 0.0) * METRES_PER_KILOMETRE
            val legDuration = legSummary?.doubleValue("time") ?: 0.0
            val shapePoints =
                leg
                    .stringValue("shape")
                    ?.takeIf { shape -> shape.isNotEmpty() }
                    ?.let(Polyline6::decode)
                    .orEmpty()
            // Legs share the stop vertex, so a leg that begins where the last
            // one ended starts at that existing point, not one past it.
            val startsAtPrevious = geometry.isNotEmpty() && shapePoints.firstOrNull() == geometry.lastOrNull()
            val startIndex = if (startsAtPrevious) geometry.size - 1 else geometry.size
            for (point in shapePoints) {
                if (geometry.lastOrNull() != point) {
                    geometry += point
                }
            }
            segments +=
                RouteSegment(
                    startIndex = startIndex,
                    endIndex = geometry.size,
                    distanceMeters = legDistance,
                    durationSeconds = legDuration,
                )
            distanceMeters += legDistance
            durationSeconds += legDuration

            for (maneuver in leg.arrayValue("maneuvers").orEmpty().filterIsInstance<JsonObject>()) {
                val type = maneuver.stringValue("type")
                // Valhalla ends every leg at "your destination", a stop's too.
                val endText =
                    if (legIndex < legs.lastIndex) stopTexts[type] else destinationText.takeIf { type == DESTINATION_TYPE }
                instructions +=
                    RouteInstruction(
                        text = endText ?: maneuver.stringValue("instruction").orEmpty(),
                        streetName = maneuver.stringValue("street_name"),
                        distanceAlongRouteMeters = distanceAlongRouteMeters,
                        durationSeconds = maneuver.doubleValue("time") ?: 0.0,
                        maneuver = type,
                    )
                distanceAlongRouteMeters +=
                    (maneuver.doubleValue("length") ?: 0.0) * METRES_PER_KILOMETRE
            }
        }

        if (geometry.size < 2) {
            return Outcome.Failure(AppError.CorruptData)
        }
        return Outcome.Success(
            Route(
                geometry = geometry,
                distanceMeters =
                    summary?.doubleValue("length")?.times(METRES_PER_KILOMETRE)
                        ?: distanceMeters,
                durationSeconds = summary?.doubleValue("time") ?: durationSeconds,
                segments = segments,
                instructions = instructions,
                rawResponse = raw,
            ),
        )
    }

    private fun parseObject(raw: String): JsonObject? = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    private fun JsonObject.objectValue(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arrayValue(key: String): JsonArray? = this[key] as? JsonArray

    private fun JsonObject.stringValue(key: String): String? {
        val element = this[key] as? JsonPrimitive ?: return null
        return element.contentOrNull
    }

    private fun JsonObject.doubleValue(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
}
