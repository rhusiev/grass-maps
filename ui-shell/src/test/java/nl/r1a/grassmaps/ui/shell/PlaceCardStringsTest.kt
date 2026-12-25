package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every card chrome label exists in English and in Ukrainian. */
class PlaceCardStringsTest {
    @Test
    fun englishAndUkrainianCarryTheSameKeys() {
        val english = resources(ENGLISH)
        val ukrainian = resources(UKRAINIAN)

        assertEquals(english.keys, ukrainian.keys)
        assertTrue(english.keys.containsAll(CHROME_KEYS))
        for ((key, value) in english + ukrainian) {
            assertTrue("$key is blank", value.isNotBlank())
        }
    }

    private fun resources(path: String): Map<String, String> =
        Regex("""<string name="([^"]+)">([^<]*)</string>""")
            .findAll(File(path).readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private companion object {
        const val ENGLISH = "src/main/res/values/strings.xml"
        const val UKRAINIAN = "src/main/res/values-uk/strings.xml"

        val CHROME_KEYS =
            setOf(
                "place_card_opening_hours",
                "place_card_opening_state",
                "place_card_open",
                "place_card_closed",
                "place_card_unknown",
                "place_card_close",
                "place_card_pane_title",
                "place_card_route_eta",
                "place_card_save",
                "place_card_share",
                "place_card_open_action",
                "place_card_time_estimate",
                "place_card_closes",
                "place_card_opens",
                "place_card_hours_all_day",
                "place_card_hours_daily",
                "place_card_hours_holidays",
                "place_card_hours_off",
                "place_card_coordinate_next",
                "place_card_labelled",
                "place_card_note",
                "saved_screen_place_actions",
                "favourites_lists_close",
                "favourites_lists_undo",
                "favourites_lists_no_list",
                "favourites_lists_home",
                "favourites_lists_work",
                "favourites_lists_sort",
                "favourites_lists_sort_insertion",
                "favourites_lists_sort_name_ascending",
                "favourites_lists_sort_name_descending",
                "favourites_lists_sort_list_then_name",
                "favourites_lists_no_matches",
                "search_title",
                "search_hint",
                "search_close",
                "search_no_matches",
                "search_not_ready",
                "search_loading",
                "search_online_off_sends_position",
                "search_online_off_no_position",
                "search_online_on_sends_position",
                "search_online_on_no_position",
                "search_online_enable",
                "search_online_badge",
                "search_position_allow",
                "search_position_stop",
            )
    }
}
