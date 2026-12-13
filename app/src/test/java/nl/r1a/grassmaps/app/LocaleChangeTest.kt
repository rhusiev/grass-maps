package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.core.services.UiLanguage
import nl.r1a.grassmaps.core.services.uiLocale
import nl.r1a.grassmaps.plugin.api.model.StyleId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** The in-app language applies without a restart and never rebuilds the map surface. */
class LocaleChangeTest {
    private val style = StyleId("meadow")

    @Test
    fun aChosenLanguageResolvesIndependentlyOfThePhoneLocale() {
        assertEquals("uk", uiLocale(UiLanguage.UKRAINIAN, Locale.US).language)
        assertEquals("en", uiLocale(UiLanguage.ENGLISH, Locale.forLanguageTag("uk-UA")).language)
        assertEquals("en-GB", uiLocale(UiLanguage.ENGLISH_UK, Locale.US).toLanguageTag())
        assertEquals("uk", uiLocale(UiLanguage.SYSTEM, Locale.forLanguageTag("uk-UA")).language)
    }

    @Test
    fun changingLanguageDoesNotChangeTheMapSurfaceIdentity() {
        val before = mapSurfaceIdentity(style, UiLanguage.ENGLISH)
        val after = mapSurfaceIdentity(style, UiLanguage.UKRAINIAN)

        assertEquals(before, after)
        assertNotEquals(before, mapSurfaceIdentity(StyleId("trail"), UiLanguage.UKRAINIAN))
    }

    /**
     * `container.strings` is one reference for every language, so a `remember`
     * keyed on it keeps the old text (the Settings list stayed English). A
     * composable cannot render on the JVM, so the rule is pinned from source.
     */
    @Test
    fun noComposableReadsTheContainersStableStrings() {
        val composables = File(APP_SOURCES).walkTopDown().filter { file -> file.isFile && "@Composable" in file.readText() }.toList()

        assertTrue("the map screen is not scanned", composables.any { file -> file.name == "MapScreen.kt" })
        assertEquals(emptyList<String>(), composables.filter { file -> "container.strings" in file.readText() }.map { it.name })
    }

    private companion object {
        const val APP_SOURCES = "src/main/java/nl/r1a/grassmaps/app"
    }
}
