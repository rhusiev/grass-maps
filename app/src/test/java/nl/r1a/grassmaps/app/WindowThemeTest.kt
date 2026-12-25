package nl.r1a.grassmaps.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import nl.r1a.grassmaps.plugin.ui.api.DarkShellColors
import nl.r1a.grassmaps.plugin.ui.api.LightShellColors
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The window a cold start shows before Compose draws has the color of the map surface in both themes. */
class WindowThemeTest {
    @Test
    fun theWindowOfAColdStartMatchesTheMapSurfaceInBothThemes() {
        assertEquals(LightShellColors.map.hex(), windowColor("values"))
        assertEquals(DarkShellColors.map.hex(), windowColor("values-night"))
    }

    private fun windowColor(folder: String): String =
        File("src/main/res/$folder/themes.xml")
            .readText()
            .substringAfter("<color name=\"window_map\">")
            .substringBefore("</color>")

    private fun Color.hex(): String = "#%08X".format(toArgb())
}
