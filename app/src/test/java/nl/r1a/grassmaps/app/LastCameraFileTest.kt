package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LastCameraFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings/last-camera") }

    private fun nextStart() = LastCameraFile(file) { }

    @Test
    fun theNextStartOpensWhereTheUserLeftTheMap() {
        assertNull(nextStart().read())

        nextStart().write(Camera(GeoPoint(46.4825, 30.7233), zoom = 15.5, bearing = 90.0, tilt = 30.0))

        assertEquals(Camera(GeoPoint(46.4825, 30.7233), zoom = 15.5), nextStart().read())
    }

    @Test
    fun aDamagedFileIsNoCamera() {
        for (text in listOf("", "46.4", "46.4 30.7 x", "146.4 30.7 15", "NaN 30.7 15", "46.4 30.7 15 1")) {
            file.parentFile?.mkdirs()
            file.writeText(text)

            assertNull(text, nextStart().read())
        }
    }
}
