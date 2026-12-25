package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardEntry
import nl.r1a.grassmaps.plugin.api.model.PlaceCardLink
import nl.r1a.grassmaps.plugin.api.model.PlaceCardShortcut
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.plugin.api.model.PlaceOpeningState
import nl.r1a.grassmaps.plugin.api.service.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

/**
 * The shell drops an absent field instead of drawing an empty row (T-0208).
 * The labels resolve through `Strings`, which is why this stays a JVM test.
 */
class PlaceCardContentTest {
    @Test
    fun aWebAddressReadsAsWords() {
        assertEquals(
            "uk.wikipedia.org/wiki/Під_орлом",
            readableAddress("https://uk.wikipedia.org/wiki/%D0%9F%D1%96%D0%B4_%D0%BE%D1%80%D0%BB%D0%BE%D0%BC"),
        )
        assertEquals("example.com/a+b", readableAddress("http://example.com/a+b/"))
        assertEquals("example.com/100%", readableAddress("example.com/100%"))
    }

    @Test
    fun aBrandThatRepeatsTheNameIsNotAnotherRow() {
        fun rows(name: String) =
            placeCardContent(
                PlaceCard(name = name, attributes = listOf(entry(Keys.ATTRIBUTE_BRAND, PlaceCardValue.Text("АТБ")))),
                MapStrings(RESOLVED),
            ).attributes.map { it.value }

        assertEquals(emptyList<String>(), rows("АТБ"))
        assertEquals(listOf("АТБ"), rows("АТБ-Маркет"))
    }

    @Test
    fun everyPresentFieldBecomesARowInItsSection() {
        val card =
            PlaceCard(
                name = "Кав'ярня Левада",
                kind = "cafe",
                address = "вул. Стрийська 45",
                openingHours = "Mo-Su 08:00-22:00",
                openingState = PlaceOpeningState.OPEN,
                contacts =
                    listOf(
                        entry(Keys.PHONE, PlaceCardValue.Text("+380322970545")),
                        entry(Keys.EMAIL, PlaceCardValue.Text("cafe@levada.example")),
                    ),
                accessibility =
                    listOf(
                        entry(Keys.WHEELCHAIR_ACCESS, PlaceCardValue.Label(Keys.WHEELCHAIR_YES)),
                    ),
                attributes =
                    listOf(
                        entry(Keys.ATTRIBUTE_BRAND, PlaceCardValue.Label(Keys.YES)),
                    ),
            )

        val content = placeCardContent(card, MapStrings(RESOLVED))

        assertEquals("Кав'ярня Левада", content.name)
        assertEquals("Cafe", content.kind)
        assertEquals("вул. Стрийська 45", content.address)
        assertEquals(PlaceCardRow("Opening hours", "daily 08:00-22:00"), content.openingHours)
        assertEquals(PlaceCardRow("Status", "Open now"), content.openingState)
        assertEquals(
            listOf(
                PlaceCardRow("Phone", "+380322970545"),
                PlaceCardRow("Email", "cafe@levada.example"),
            ),
            content.contacts,
        )
        assertEquals(listOf(PlaceCardRow("Wheelchair access", "Yes")), content.accessibility)
        assertEquals(listOf(PlaceCardRow("Brand", "Yes")), content.attributes)
    }

    @Test
    fun codedAttributesReadAsWordsAndFreeTextStaysAsWritten() {
        val cuisine = "osm_places.attribute_cuisine"
        val ukrainian = TestStringCatalog.read("../plugins/osm-places/src/main/res/values-uk/strings.xml").resolver()
        val shown = { key: String, raw: String ->
            placeCardContent(PlaceCard(name = "X", kind = "cafe", attributes = listOf(entry(key, PlaceCardValue.Text(raw)))), ukrainian)
                .attributes
                .single()
                .value
        }

        assertEquals("Сніданки, торти, кава", shown(cuisine, "breakfast;cake; coffee_shop"))
        assertEquals("one name for two codes shows once", "Кава", shown(cuisine, "coffee_shop;coffee"))
        assertEquals("Піца, beef tongue", shown(cuisine, "pizza;beef_tongue"))
        assertEquals("Wi-Fi", shown("osm_places.attribute_internet_access", "wlan"))
        assertEquals("десерти, Піца", shown(cuisine, "десерти;Піца"))
        assertEquals("monobank", shown(Keys.ATTRIBUTE_BRAND, "monobank"))
        assertEquals("ТзОВ \"Кава_1\"", shown(Keys.ATTRIBUTE_BRAND, "ТзОВ \"Кава_1\""))
    }

    @Test
    fun aKnownKindIsNamedInTheActiveLanguage() {
        val kind = { path: String, card: PlaceCard -> placeCardContent(card, TestStringCatalog.read(path).resolver()).kind }
        val english = "src/main/res/values/strings.xml"
        val ukrainian = "src/main/res/values-uk/strings.xml"

        assertEquals("Pharmacy", kind(english, PlaceCard(name = "36,6", kind = "amenity=pharmacy")))
        assertEquals("Аптека", kind(ukrainian, PlaceCard(name = "36,6", kind = "amenity=pharmacy")))
        assertEquals("a saved group is the user's word", "cafe", kind(ukrainian, PlaceCard(name = "36,6", kind = "cafe", saved = true)))
    }

    @Test
    fun aPlaceWithNoNameIsTitledByItsKindOnce() {
        val strings = TestStringCatalog.read("src/main/res/values/strings.xml").resolver()
        val content = placeCardContent(PlaceCard(kind = "amenity=pharmacy"), strings)

        assertEquals("Pharmacy", content.name)
        assertEquals(null, content.kind)
    }

    @Test
    fun blankAndMissingFieldsAreDropped() {
        val card =
            PlaceCard(
                name = "  ",
                kind = null,
                address = "",
                openingHours = "   ",
                openingState = null,
                contacts =
                    listOf(
                        entry(Keys.PHONE, PlaceCardValue.Text("  ")),
                        entry("", PlaceCardValue.Text("+380322970545")),
                    ),
                accessibility = listOf(entry(Keys.WHEELCHAIR_ACCESS, PlaceCardValue.Label(" "))),
                attributes = emptyList(),
            )

        val content = placeCardContent(card, MapStrings(RESOLVED))

        assertNull(content.name)
        assertNull(content.kind)
        assertNull(content.address)
        assertNull(content.openingHours)
        assertNull(content.openingState)
        assertTrue(content.contacts.isEmpty())
        assertTrue(content.accessibility.isEmpty())
        assertTrue(content.attributes.isEmpty())
        assertTrue(content.isEmpty)
    }

    @Test
    fun anEmptyCardResolvesToNothingToDraw() {
        val content = placeCardContent(PlaceCard(), MapStrings(RESOLVED))

        assertTrue(content.isEmpty)
    }

    @Test
    fun everyOpenStateBecomesALocalisedStatusRow() {
        val expected =
            mapOf(
                PlaceOpeningState.OPEN to "Open now",
                PlaceOpeningState.CLOSED to "Closed now",
                PlaceOpeningState.UNKNOWN to "Hours unknown",
            )

        for ((state, label) in expected) {
            val content =
                placeCardContent(
                    PlaceCard(openingHours = "Mo-Fr 09:00-18:00", openingState = state),
                    MapStrings(RESOLVED),
                    locale = Locale.US,
                )

            assertEquals(PlaceCardRow("Status", label), content.openingState)
            assertEquals(PlaceCardRow("Opening hours", "Mon-Fri 09:00-18:00"), content.openingHours)
        }
    }

    @Test
    fun hoursWithoutAStateAddNoStatusRow() {
        val content =
            placeCardContent(
                PlaceCard(openingHours = "Mo-Fr 09:00-18:00"),
                MapStrings(RESOLVED),
                locale = Locale.US,
            )

        assertEquals(PlaceCardRow("Opening hours", "Mon-Fri 09:00-18:00"), content.openingHours)
        assertNull(content.openingState)
    }

    @Test
    fun theOpeningLineNamesTheNextChangeInTheActiveLanguage() {
        val line = { path: String, state: PlaceOpeningState ->
            placeCardContent(
                PlaceCard(openingHours = "Mo-Su 08:00-22:00", openingState = state, openingChangesAt = LocalTime.of(8, 0)),
                TestStringCatalog.read(path).resolver(),
                locale = Locale.US,
            ).openingChange
        }

        assertEquals("closes 08:00", line(ENGLISH, PlaceOpeningState.OPEN))
        assertEquals("opens 08:00", line(ENGLISH, PlaceOpeningState.CLOSED))
        assertEquals("відчиняється о 08:00", line(UKRAINIAN, PlaceOpeningState.CLOSED))
        assertNull(line(ENGLISH, PlaceOpeningState.UNKNOWN))
    }

    @Test
    fun openingHoursReadAsWordsAndKeepWhatTheyCannotName() {
        val strings = TestStringCatalog.read(ENGLISH).resolver()
        val text = { raw: String -> openingHoursText(raw, strings, Locale.US) }

        assertEquals("open 24 hours", text("24/7"))
        assertEquals("daily 08:00-22:00", text("Mo-Su 08:00-22:00"))
        assertEquals("Mon-Fri 09:00-18:00, Sat 10:00-15:00, Sun closed", text("Mo-Fr 09:00-18:00; Sa 10:00-15:00; Su off"))
        assertEquals("Mon 09:00-12:00 \"Mo is by phone\"", text("Mo 09:00-12:00 \"Mo is by phone\""))
        assertEquals("sunrise-sunset", text("sunrise-sunset"))
    }

    @Test
    fun copyTakesTheNotationOnScreen() {
        val link = PlaceCardLink(PlaceCardAction.COPY_COORDINATES, "49.82174, 24.02391")
        val rows = listOf(PlaceCardRow("Decimal degrees", "49.821740, 24.023910"), PlaceCardRow("DMS", "49°49'18.26\"N"))

        assertEquals(link, copiedNotation(link, rows, 0))
        assertEquals("49°49'18.26\"N", copiedNotation(link, rows, 1).target)
    }

    @Test
    fun coordinateRowsAndShareActionsAreDrawn() {
        val card =
            PlaceCard(
                name = "Кав'ярня Левада",
                coordinates =
                    listOf(
                        entry("share.coordinate_decimal", PlaceCardValue.Text("49.821740, 24.023910")),
                        entry("share.coordinate_dms", PlaceCardValue.Text("49°49'18.26\"N, 24°01'26.08\"E")),
                        entry("share.coordinate_ddm", PlaceCardValue.Text("49°49.3044'N, 24°01.4346'E")),
                    ),
                shortcuts =
                    listOf(
                        PlaceCardShortcut(
                            labelKey = "share.copy_coordinates",
                            link = PlaceCardLink(PlaceCardAction.COPY_COORDINATES, "49.821740, 24.023910"),
                        ),
                        PlaceCardShortcut(
                            labelKey = "share.share_place",
                            link = PlaceCardLink(PlaceCardAction.SHARE, "https://www.openstreetmap.org/node/42"),
                        ),
                        PlaceCardShortcut(
                            labelKey = "share.open_in",
                            link = PlaceCardLink(PlaceCardAction.OPEN_IN, "geo:49.821740,24.023910"),
                        ),
                    ),
            )

        val content = placeCardContent(card, MapStrings(RESOLVED))

        assertEquals(
            listOf(
                PlaceCardRow("Decimal degrees", "49.821740, 24.023910"),
                PlaceCardRow("DMS", "49°49'18.26\"N, 24°01'26.08\"E"),
                PlaceCardRow("DDM", "49°49.3044'N, 24°01.4346'E"),
            ),
            content.coordinates,
        )
        assertEquals(
            listOf("Copy coordinates", "Share place", "Open in another app"),
            content.shortcuts.map { it.label },
        )
        assertEquals(
            PlaceCardAction.COPY_COORDINATES,
            content.shortcuts
                .first()
                .link.action,
        )
        assertEquals("https://www.openstreetmap.org/node/42", content.shortcuts[1].link.target)
        assertEquals("geo:49.821740,24.023910", content.shortcuts[2].link.target)
    }

    @Test
    fun absentCoordinatesAndActionsDrawNothing() {
        val card = PlaceCard(name = "Кав'ярня Левада")
        val content = placeCardContent(card, MapStrings(RESOLVED))

        assertTrue(content.coordinates.isEmpty())
        assertTrue(content.shortcuts.isEmpty())
    }

    @Test
    fun aLinkedContactRowKeepsItsTargetForTheHost() {
        val card =
            PlaceCard(
                contacts =
                    listOf(
                        PlaceCardEntry(
                            labelKey = Keys.PHONE,
                            value = PlaceCardValue.Text("+380322970545"),
                            link = PlaceCardLink(PlaceCardAction.CALL, "tel:+380322970545"),
                        ),
                    ),
            )

        val content = placeCardContent(card, MapStrings(RESOLVED))

        assertEquals(
            listOf(PlaceCardRow("Phone", "+380322970545", PlaceCardLink(PlaceCardAction.CALL, "tel:+380322970545"))),
            content.contacts,
        )
    }

    @Test
    fun theSheetIsBottomAnchoredWithAHandleAndAPinnedRouteAction() {
        val content = placeCardContent(cardWithCoordinatesAndActions(), MapStrings(RESOLVED))

        val sheet = placeCardSheet(content, MapStrings(RESOLVED))

        assertEquals(SheetAnchor.Bottom, sheet.anchor)
        assertTrue(sheet.hasHandle)
        assertEquals(PlaceCardPrimaryAction.Route, sheet.primaryAction)
        assertEquals("Route", sheet.routeLabel)
        assertEquals("Save", sheet.saveLabel)
        assertNull("a card without a position claims a distance", sheet.eta)
        assertEquals(3, sheet.coordinates.size)
        assertTrue(sheet.shortcuts.any { it.label == "Share place" })
        assertTrue(sheet.shortcuts.any { it.label == "Open in another app" })
        assertEquals(
            listOf(PlaceCardTileAction.Save, PlaceCardTileAction.Share, PlaceCardTileAction.Open),
            sheet.tiles.map { it.action },
        )
        assertEquals(listOf("Save", "Share", "Open"), sheet.tiles.map { it.label })
        assertNull(sheet.tiles.first().link)
        assertEquals(PlaceCardAction.SHARE, sheet.tiles[1].link?.action)
        assertEquals(PlaceCardAction.OPEN_IN, sheet.tiles[2].link?.action)
    }

    @Test
    fun theCopyShortcutMovesBesideTheCoordinateRow() {
        val content = placeCardContent(cardWithCoordinatesAndActions(), MapStrings(RESOLVED))

        val sheet = placeCardSheet(content, MapStrings(RESOLVED))

        assertEquals(PlaceCardAction.COPY_COORDINATES, sheet.copyLink?.action)
        assertEquals("https://www.openstreetmap.org/node/42", sheet.tiles[1].link?.target)
        assertEquals(3, sheet.tiles.size)
    }

    @Test
    fun theRouteActionReachesTheCaller() {
        var calls = 0

        invokePlaceCardPrimary(PlaceCardPrimaryAction.Route) { calls += 1 }

        assertEquals(1, calls)
    }

    private fun cardWithCoordinatesAndActions(): PlaceCard =
        PlaceCard(
            name = "Кав'ярня Левада",
            kind = "cafe",
            coordinates =
                listOf(
                    entry("share.coordinate_decimal", PlaceCardValue.Text("49.821740, 24.023910")),
                    entry("share.coordinate_dms", PlaceCardValue.Text("49°49'18.26\"N, 24°01'26.08\"E")),
                    entry("share.coordinate_ddm", PlaceCardValue.Text("49°49.3044'N, 24°01.4346'E")),
                ),
            shortcuts =
                listOf(
                    PlaceCardShortcut(
                        labelKey = "share.copy_coordinates",
                        link = PlaceCardLink(PlaceCardAction.COPY_COORDINATES, "49.821740, 24.023910"),
                    ),
                    PlaceCardShortcut(
                        labelKey = "share.share_place",
                        link = PlaceCardLink(PlaceCardAction.SHARE, "https://www.openstreetmap.org/node/42"),
                    ),
                    PlaceCardShortcut(
                        labelKey = "share.open_in",
                        link = PlaceCardLink(PlaceCardAction.OPEN_IN, "geo:49.821740,24.023910"),
                    ),
                ),
        )

    private fun entry(
        labelKey: String,
        value: PlaceCardValue,
    ): PlaceCardEntry = PlaceCardEntry(labelKey = labelKey, value = value)

    private class MapStrings(
        private val values: Map<String, String>,
    ) : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String = values[key] ?: key

        override fun contains(key: String): Boolean = key in values
    }

    private object Keys {
        const val PHONE = "osm_places.phone"
        const val EMAIL = "osm_places.email"
        const val WHEELCHAIR_ACCESS = "osm_places.wheelchair_access"
        const val WHEELCHAIR_YES = "osm_places.wheelchair_yes"
        const val ATTRIBUTE_BRAND = "osm_places.attribute_brand"
        const val YES = "osm_places.yes"
    }

    private companion object {
        const val ENGLISH = "src/main/res/values/strings.xml"
        const val UKRAINIAN = "src/main/res/values-uk/strings.xml"
        val RESOLVED =
            mapOf(
                "place_card_opening_hours" to "Opening hours",
                "place_card_opening_state" to "Status",
                "place_card_open" to "Open now",
                "place_card_closed" to "Closed now",
                "place_card_unknown" to "Hours unknown",
                "place_card_hours_daily" to "daily",
                "place_card_route" to "Route",
                "place_card_route_eta" to "Route · %1\$s",
                "place_card_save" to "Save",
                "place_card_share" to "Share",
                "place_card_open_action" to "Open",
                "share.coordinate_decimal" to "Decimal degrees",
                "share.coordinate_dms" to "DMS",
                "share.coordinate_ddm" to "DDM",
                "share.copy_coordinates" to "Copy coordinates",
                "share.share_place" to "Share place",
                "share.open_in" to "Open in another app",
                Keys.PHONE to "Phone",
                Keys.EMAIL to "Email",
                Keys.WHEELCHAIR_ACCESS to "Wheelchair access",
                Keys.WHEELCHAIR_YES to "Yes",
                Keys.ATTRIBUTE_BRAND to "Brand",
                Keys.YES to "Yes",
            )
    }
}
