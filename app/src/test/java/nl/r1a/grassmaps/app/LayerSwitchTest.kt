package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.error.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayerSwitchTest {
    @Test
    fun contoursStartOnWhenNoSettingWasSaved() {
        val settings = LayerSwitch(file = null)

        assertTrue(settings.isEnabled())
        assertEquals(LayerSwitch.DEFAULT_ENABLED, settings.enabled.value)
    }

    @Test
    fun switchingOffPersistsAcrossANewInstance() {
        val file = File.createTempFile("contours-settings", ".json").also { it.deleteOnExit() }

        val first = LayerSwitch(file)
        assertEquals(Outcome.Success(Unit), first.setEnabled(false))

        val second = LayerSwitch(file)
        assertFalse(second.isEnabled())
        assertEquals("""{"enabled":false}""", file.readText())
    }

    @Test
    fun aCorruptSettingFallsBackToOn() {
        val file = File.createTempFile("contours-settings", ".json").also { it.deleteOnExit() }
        file.writeText("{not json")

        assertTrue(LayerSwitch(file).isEnabled())
    }

    @Test
    fun theGoldenOverrideWinsWithoutRewritingTheFile() {
        val file = File.createTempFile("contours-settings", ".json").also { it.deleteOnExit() }
        LayerSwitch(file).setEnabled(true)

        val overridden = LayerSwitch(file, override = { false })

        assertFalse(overridden.isEnabled())
        assertEquals("""{"enabled":true}""", file.readText())
    }

    @Test
    fun theGoldenExtraNameIsStable() {
        assertEquals("map.contours.enabled", LayerSwitch.EXTRA_CONTOURS_ENABLED)
    }

    @Test
    fun aLayerThatStartsOffStaysOffUntilTheUserTurnsItOn() {
        val file = File.createTempFile("cycling-routes", ".json").also { it.delete() }

        assertFalse(LayerSwitch(file, defaultEnabled = false).isEnabled())
        LayerSwitch(file, defaultEnabled = false).setEnabled(true)

        assertTrue(LayerSwitch(file, defaultEnabled = false).isEnabled())
    }
}
