package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import java.io.File
import java.io.IOException

/**
 * Remembers where the user left the map, as `latitude longitude zoom` in [file],
 * so the next start opens there. The map always opens north up and flat, so
 * bearing and tilt are not kept. The file stays on the phone: no backup rule
 * includes it.
 */
internal class LastCameraFile(
    private val file: File,
    private val log: (String) -> Unit,
) {
    /** The camera of the last run, or null when none was stored or it cannot be read. */
    @Synchronized
    fun read(): Camera? =
        try {
            if (file.isFile) parse(file.readText()) else null
        } catch (exception: IOException) {
            log("last camera not read: $exception")
            null
        }

    @Synchronized
    fun write(camera: Camera) {
        try {
            file.parentFile?.mkdirs()
            val partial = File(file.parentFile, "${file.name}.part")
            partial.writeText("${camera.center.latitude} ${camera.center.longitude} ${camera.zoom}")
            if (!partial.renameTo(file)) throw IOException("cannot replace ${file.name}")
        } catch (exception: IOException) {
            log("last camera not stored: $exception")
        }
    }

    private fun parse(text: String): Camera? {
        val values = text.trim().split(' ').mapNotNull { it.toDoubleOrNull() }
        if (values.size != FIELDS) return null
        val (latitude, longitude, zoom) = values
        val valid = latitude in -MAX_LATITUDE..MAX_LATITUDE && longitude in -MAX_LONGITUDE..MAX_LONGITUDE && zoom in 0.0..MAX_ZOOM
        return if (valid) Camera(center = GeoPoint(latitude, longitude), zoom = zoom) else null
    }

    private companion object {
        const val FIELDS = 3
        const val MAX_LATITUDE = 90.0
        const val MAX_LONGITUDE = 180.0
        const val MAX_ZOOM = 22.0
    }
}
