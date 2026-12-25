package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardEntry
import nl.r1a.grassmaps.plugin.api.model.PlaceCardLink
import nl.r1a.grassmaps.plugin.api.model.PlaceCardShortcut
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.plugin.api.model.PlaceOpeningState
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import java.net.URLDecoder
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * One drawn row: the label and the value the active language resolved, plus the
 * link the row launches when it has one (T-0210 completes the T-0208 links).
 */
data class PlaceCardRow(
    val label: String,
    val value: String,
    val link: PlaceCardLink? = null,
)

/**
 * The card content with every label resolved and every absent field already
 * dropped, so the composable never draws an empty row.
 */
data class PlaceCardContent(
    val name: String?,
    val kind: String?,
    val address: String?,
    /** The place point, used with the caller's position for the subtitle estimate (T-0612). */
    val position: GeoPoint? = null,
    val openingHours: PlaceCardRow?,
    val openingState: PlaceCardRow?,
    /** "closes 22:00" or "opens 08:00", or null when the next change is unknown or far away. */
    val openingChange: String? = null,
    /** Whether the place is open now; null when its hours do not say. */
    val open: Boolean? = null,
    /** The glyph and colour the place has in the search list and on the map. */
    val iconKey: SearchCategoryIconKey = SearchCategoryIconKey.Pin,
    val contacts: List<PlaceCardRow>,
    val accessibility: List<PlaceCardRow>,
    val attributes: List<PlaceCardRow>,
    val coordinates: List<PlaceCardRow>,
    val shortcuts: List<PlaceCardShortcutRow>,
    /** True for a place that is already saved: the sheet then shows that instead of a Save action. */
    val saved: Boolean = false,
) {
    val isEmpty: Boolean
        get() =
            name == null &&
                kind == null &&
                address == null &&
                openingHours == null &&
                openingState == null &&
                contacts.isEmpty() &&
                accessibility.isEmpty() &&
                attributes.isEmpty() &&
                coordinates.isEmpty() &&
                shortcuts.isEmpty()
}

/** One resolved action button: the label and the effect the host launches. */
data class PlaceCardShortcutRow(
    val label: String,
    val link: PlaceCardLink,
)

/** Where the place card sits over the map (T-0612). */
enum class SheetAnchor {
    Bottom,
}

/** The one action pinned to the bottom of the place sheet (T-0612). */
enum class PlaceCardPrimaryAction {
    Route,
}

/** What one tile in the sheet's single action row launches (review 4 P1 2). */
enum class PlaceCardTileAction {
    Save,

    /** The place is saved: a state in Save's slot, which launches nothing. */
    Saved,
    Share,
    Open,
}

/**
 * One tile in the action row. Save keeps the host callback; Share and Open keep
 * the link the card model supplied, so the row draws nothing the card cannot do.
 */
data class PlaceCardTile(
    val action: PlaceCardTileAction,
    val label: String,
    val link: PlaceCardLink? = null,
)

/**
 * The sheet structure the host draws, resolved here so a JVM test can check it
 * without a Compose renderer (T-0612). The host lays out every part from this
 * value: the anchor, the handle, the distance and time, the pinned action, the
 * tile row and the copy action that sits beside the coordinate row.
 */
data class PlaceCardSheet(
    val anchor: SheetAnchor,
    val hasHandle: Boolean,
    val eta: PlaceCardEta?,
    val coordinates: List<PlaceCardRow>,
    val shortcuts: List<PlaceCardShortcutRow>,
    val tiles: List<PlaceCardTile>,
    val copyLink: PlaceCardLink?,
    val saveLabel: String,
    val routeLabel: String,
    val primaryAction: PlaceCardPrimaryAction,
)

/** Resolves the bottom sheet for one place card. */
fun placeCardSheet(
    content: PlaceCardContent,
    strings: Strings,
    origin: GeoPoint? = null,
    units: UnitSystem = UnitSystem.Metric,
    profile: RouteProfile = RouteProfile.Walk,
    locale: Locale = Locale.getDefault(),
): PlaceCardSheet {
    val eta = placeCardEta(origin, content.position, profile, units, strings, locale)
    val shortcutLink = { action: PlaceCardAction ->
        content.shortcuts.firstOrNull { it.link.action == action }?.link
    }
    val tiles =
        buildList {
            add(
                if (content.saved) {
                    PlaceCardTile(PlaceCardTileAction.Saved, strings.resolve(SAVED_STATE_LABEL))
                } else {
                    PlaceCardTile(PlaceCardTileAction.Save, strings.resolve(SAVE_ACTION_LABEL))
                },
            )
            shortcutLink(PlaceCardAction.SHARE)?.let { link ->
                add(PlaceCardTile(PlaceCardTileAction.Share, strings.resolve(SHARE_ACTION_LABEL), link))
            }
            shortcutLink(PlaceCardAction.OPEN_IN)?.let { link ->
                add(PlaceCardTile(PlaceCardTileAction.Open, strings.resolve(OPEN_ACTION_LABEL), link))
            }
        }
    return PlaceCardSheet(
        anchor = SheetAnchor.Bottom,
        hasHandle = true,
        eta = eta,
        coordinates = content.coordinates,
        shortcuts = content.shortcuts,
        tiles = tiles,
        copyLink = shortcutLink(PlaceCardAction.COPY_COORDINATES),
        saveLabel = strings.resolve(SAVE_ACTION_LABEL),
        routeLabel =
            eta?.timeText?.let { strings.resolve(PLACE_CARD_ROUTE_ETA, listOf(it)) }
                ?: strings.resolve(ROUTE_ACTION_LABEL),
        primaryAction = PlaceCardPrimaryAction.Route,
    )
}

/** Runs the sheet's pinned action through its caller. */
fun invokePlaceCardPrimary(
    action: PlaceCardPrimaryAction,
    onRoute: () -> Unit,
) {
    when (action) {
        PlaceCardPrimaryAction.Route -> onRoute()
    }
}

/**
 * Resolves a card's label keys through [strings] and drops blank fields.
 *
 * This is the whole display decision, kept out of the composable so a JVM test
 * can prove that a field the source does not carry is omitted and never shown
 * empty. The coordinate rows and the action buttons arrive on the card model
 * (T-0210); an absent list draws no section and no button.
 *
 * [saved] is whether the library holds the place now. The card only knows
 * whether it was opened from the library.
 */
fun placeCardContent(
    card: PlaceCard,
    strings: Strings,
    saved: Boolean = card.saved,
    locale: Locale = Locale.getDefault(),
): PlaceCardContent {
    // A card opened from the library carries the user's own group here, not an OSM kind.
    val kind = card.kind.nonBlank()?.let { kind -> if (card.saved) kind else placeKindLabel(kind, strings) }
    val name = card.name.nonBlank() ?: kind
    return PlaceCardContent(
        name = name,
        // A place named by its kind does not say it twice.
        kind = kind.takeIf { it != name },
        position = card.position,
        address = card.address.nonBlank(),
        openingHours =
            card.openingHours.nonBlank()?.let { hours ->
                PlaceCardRow(label = strings.resolve(OPENING_HOURS_LABEL), value = openingHoursText(hours, strings, locale))
            },
        openingState =
            card.openingState?.let { state ->
                val label = strings.resolve(OPENING_STATE_LABEL).nonBlank()
                val value = strings.resolve(openingStateKey(state)).nonBlank()
                if (label == null || value == null) null else PlaceCardRow(label = label, value = value)
            },
        openingChange = openingChange(card, strings, locale),
        open =
            when (card.openingState) {
                PlaceOpeningState.OPEN -> true
                PlaceOpeningState.CLOSED -> false
                PlaceOpeningState.UNKNOWN, null -> null
            },
        // A saved card's kind is the user's group, which has no category.
        iconKey = if (card.saved) SearchCategoryIconKey.Pin else searchCategoryIconKey(card.kind),
        contacts = card.contacts.rows(strings),
        accessibility = card.accessibility.rows(strings),
        // A chain shop's brand is usually its name, which the title already says.
        attributes =
            card.attributes
                .filterNot { entry -> (entry.value as? PlaceCardValue.Text)?.text?.equals(card.name, ignoreCase = true) == true }
                .withCodesInWords(strings)
                .rows(strings),
        coordinates = card.coordinates.rows(strings),
        shortcuts = card.shortcuts.shortcutRows(strings),
        saved = saved,
    )
}

private fun openingChange(
    card: PlaceCard,
    strings: Strings,
    locale: Locale,
): String? {
    val key =
        when (card.openingState) {
            PlaceOpeningState.OPEN -> OPENING_CLOSES
            PlaceOpeningState.CLOSED -> OPENING_OPENS
            PlaceOpeningState.UNKNOWN, null -> return null
        }
    val time = card.openingChangesAt ?: return null
    return strings.resolve(key, listOf(time.format(DateTimeFormatter.ofPattern(CLOCK_PATTERN, locale))))
}

/**
 * OSM's opening hours in words: its two-letter days become the language's own,
 * a value for the whole week reads "daily", and each rule is separated by a
 * comma. Anything else in the value stays as the mapper wrote it.
 */
internal fun openingHoursText(
    raw: String,
    strings: Strings,
    locale: Locale,
): String {
    if (raw.trim() == ALL_DAY) {
        return strings.resolve(OPENING_ALL_DAY)
    }
    // Quoted text is a comment, so no word in it is a day.
    val rules = raw.substringBefore('"')
    val worded =
        rules
            .replace(WHOLE_WEEK) { strings.resolve(OPENING_DAILY) }
            .replace(OSM_DAY) { match ->
                DayOfWeek.of(OSM_DAYS.indexOf(match.value) + 1).getDisplayName(TextStyle.SHORT, locale)
            }.replace(OSM_HOLIDAY) { strings.resolve(OPENING_HOLIDAYS) }
            .replace(OSM_CLOSED) { strings.resolve(OPENING_OFF) }
            .replace(RULE_BREAK, ", ")
    return worded + raw.substring(rules.length)
}

private fun List<PlaceCardEntry>.rows(strings: Strings): List<PlaceCardRow> =
    mapNotNull { entry ->
        val label = strings.resolve(entry.labelKey).nonBlank()
        val value = entry.value.text(strings)
        if (label == null || value == null) {
            null
        } else {
            val shown = if (entry.link?.action == PlaceCardAction.OPEN_WEBSITE) readableAddress(value) else value
            PlaceCardRow(label = label, value = shown, link = entry.link)
        }
    }

/** A web address as people read it: no scheme, and "%D0%9F" as the letter it stands for. */
internal fun readableAddress(address: String): String {
    val short = address.substringAfter("://").removeSuffix("/")
    // The decoder reads "+" as a space, which it is not in a path.
    return runCatching { URLDecoder.decode(short.replace("+", "%2B"), Charsets.UTF_8.name()) }.getOrDefault(short)
}

private fun List<PlaceCardShortcut>.shortcutRows(strings: Strings): List<PlaceCardShortcutRow> =
    mapNotNull { shortcut ->
        strings.resolve(shortcut.labelKey).nonBlank()?.let { label ->
            PlaceCardShortcutRow(label = label, link = shortcut.link)
        }
    }

private fun PlaceCardValue.text(strings: Strings): String? =
    when (this) {
        is PlaceCardValue.Text -> text.nonBlank()
        is PlaceCardValue.Label -> strings.resolve(key).nonBlank()
    }

/** The attribute rows with their OSM codes in words; other text stays as the mapper wrote it. */
private fun List<PlaceCardEntry>.withCodesInWords(strings: Strings): List<PlaceCardEntry> =
    map { entry ->
        val value = entry.value
        if (value is PlaceCardValue.Text) {
            entry.copy(value = PlaceCardValue.Text(codesInWords(value.text, entry.labelKey, strings)))
        } else {
            entry
        }
    }

/**
 * OSM's coded values in words: "coffee_shop;pizza" reads "Coffee, pizza". The
 * names are string resources found by convention, `<labelKey>.<code>`; a code
 * without one only loses its underscores. A brand or an operator is free text:
 * when a value is not all codes, only its separators change.
 */
private fun codesInWords(
    raw: String,
    labelKey: String,
    strings: Strings,
): String {
    val codes = raw.split(';').map { it.trim() }.filter { it.isNotEmpty() }
    if (!codes.all { OSM_CODE.matches(it) }) return codes.joinToString(", ")
    val words =
        codes
            .map { code ->
                val key = "$labelKey.$code"
                if (strings.contains(key)) strings.resolve(key) else code.replace('_', ' ')
            }.distinct()
    if (words == codes) return words.joinToString(", ")
    return words.joinToString(", ").replaceFirstChar { it.uppercase() }
}

private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** The shell-owned chrome label for the raw opening-hours string. */
internal const val OPENING_HOURS_LABEL = "place_card_opening_hours"

/** The shell-owned chrome label for the open state. */
internal const val OPENING_STATE_LABEL = "place_card_opening_state"

private const val OPENING_CLOSES = "place_card_closes"
private const val OPENING_OPENS = "place_card_opens"
private const val OPENING_ALL_DAY = "place_card_hours_all_day"
private const val OPENING_DAILY = "place_card_hours_daily"
private const val OPENING_HOLIDAYS = "place_card_hours_holidays"
private const val OPENING_OFF = "place_card_hours_off"
private const val CLOCK_PATTERN = "HH:mm"
private const val ALL_DAY = "24/7"
private val OSM_DAYS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
private val WHOLE_WEEK = Regex("""\bMo-Su\b""")
private val OSM_DAY = Regex("""\b(Mo|Tu|We|Th|Fr|Sa|Su)\b""")
private val OSM_HOLIDAY = Regex("""\bPH\b""")
private val OSM_CLOSED = Regex("""\b(off|closed)\b""")
private val RULE_BREAK = Regex("""\s*;\s*""")

/** The shape of a coded OSM value; free text has capitals, spaces or other letters. */
private val OSM_CODE = Regex("[a-z0-9_]+")

/** The primary action pinned to the bottom of the sheet. */
internal const val ROUTE_ACTION_LABEL = "place_card_route"

/** The save tile beside Share and Open. */
internal const val SAVE_ACTION_LABEL = "place_card_save"

/** The state that takes the save tile's slot once the place is saved. */
internal const val SAVED_STATE_LABEL = "place_card_saved"

/** The share tile beside Save and Open. */
internal const val SHARE_ACTION_LABEL = "place_card_share"

/** The open-in tile beside Save and Share. */
internal const val OPEN_ACTION_LABEL = "place_card_open_action"

/** The pinned Route label, timed from the same straight-line estimate as the line under the name. */
internal const val PLACE_CARD_ROUTE_ETA = "place_card_route_eta"

/** The i18n key for one open state. */
internal fun openingStateKey(state: PlaceOpeningState): String =
    when (state) {
        PlaceOpeningState.OPEN -> "place_card_open"
        PlaceOpeningState.CLOSED -> "place_card_closed"
        PlaceOpeningState.UNKNOWN -> "place_card_unknown"
    }
