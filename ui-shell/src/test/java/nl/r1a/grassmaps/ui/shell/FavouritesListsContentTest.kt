package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouriteSpecial
import nl.r1a.grassmaps.plugin.api.service.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The lists sheet controls resolver (T-0213): close and undo in the active language. */
class FavouritesListsContentTest {
    @Test
    fun theControlsUseTheActiveLanguage() {
        val content = favouritesListsContent(FavouriteListsState(undoAvailable = true), MapStrings(UKRAINIAN))

        assertEquals("Закрити списки", content.close)
        assertEquals("Скасувати", content.undo)
        assertTrue(content.undoAvailable)
    }

    @Test
    fun theUndoOfADeletionNamesThePlace() {
        val deleted = FavouriteListsState(undoAvailable = true, undoDeletes = "Svit Kavy")
        val message = { path: String -> favouritesListsContent(deleted, TestStringCatalog.read(path).resolver()).undoMessage }

        assertEquals("Deleted Svit Kavy", message("src/main/res/values/strings.xml"))
        assertEquals("Видалено: Svit Kavy", message("src/main/res/values-uk/strings.xml"))
        assertEquals("", favouritesListsContent(FavouriteListsState(undoAvailable = true), MapStrings(ENGLISH)).undoMessage)
    }

    /** After Set as Home the bar names the action instead of showing a bare Undo. */
    @Test
    fun theUndoOfSettingHomeOrWorkNamesThePlace() {
        val home =
            FavouriteListsState(undoAvailable = true, undoSpecial = FavouriteSpecial.HOME, undoSpecialName = "Svit Kavy")
        val work =
            FavouriteListsState(undoAvailable = true, undoSpecial = FavouriteSpecial.WORK, undoSpecialName = "Svit Kavy")
        val message = { state: FavouriteListsState, path: String ->
            favouritesListsContent(state, TestStringCatalog.read(path).resolver()).undoMessage
        }

        assertEquals("Set as Home: Svit Kavy", message(home, "src/main/res/values/strings.xml"))
        assertEquals("Позначено як дім: Svit Kavy", message(home, "src/main/res/values-uk/strings.xml"))
        assertEquals("Set as Work: Svit Kavy", message(work, "src/main/res/values/strings.xml"))
        assertEquals("Позначено як роботу: Svit Kavy", message(work, "src/main/res/values-uk/strings.xml"))
    }

    @Test
    fun anEmptyLibraryKeepsItsUndoState() {
        val content = favouritesListsContent(FavouriteListsState(), MapStrings(ENGLISH))

        assertEquals("Close the lists", content.close)
        assertEquals("Undo", content.undo)
        assertFalse(content.undoAvailable)
    }

    @Test
    fun coloursParseInBothOsmAndFormatsAndAnUnknownOneIsDropped() {
        assertEquals(0xFFE53935L, favouriteColour("#E53935"))
        assertEquals(0xFF4E4EFFL, favouriteColour("#ff4e4eff"))
        assertNull(favouriteColour("red"))
        assertNull(favouriteColour("#12345"))
        assertNull(favouriteColour("#GGGGGG"))
        assertNull(favouriteColour(""))
    }

    @Test
    fun everyPresetIsAValidArgbColour() {
        for (preset in PRESET_COLOURS) {
            assertTrue("$preset does not parse", favouriteColour(preset) != null)
        }
    }

    private class MapStrings(
        private val values: Map<String, String>,
    ) : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String = values[key] ?: key

        override fun contains(key: String): Boolean = key in values
    }

    private companion object {
        val ENGLISH =
            mapOf(
                CLOSE_KEY to "Close the lists",
                UNDO_KEY to "Undo",
            )

        val UKRAINIAN =
            mapOf(
                CLOSE_KEY to "Закрити списки",
                UNDO_KEY to "Скасувати",
            )
    }
}
