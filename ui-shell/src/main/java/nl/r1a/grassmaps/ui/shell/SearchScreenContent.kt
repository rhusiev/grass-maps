package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.layout.size
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceOpeningState
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import nl.r1a.grassmaps.plugin.api.provider.PlaceSource
import nl.r1a.grassmaps.plugin.api.service.Strings
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One result row: the place's name and its human-readable address or brand. An
 * exact index kind is a machine tag such as `amenity=cafe`, so it stays in
 * [kind] for the header and glyph but never becomes a displayed label. [online]
 * marks a row that came from the network (T-0212).
 *
 * The canon shows the kind, address, distance and open state as separate
 * fields (T-0612). Each is null when the hit carries no value for it, so the
 * screen omits the field rather than printing a guess. [detail] stays as the
 * one-line human-readable fallback for surfaces that have no room for the
 * separate fields.
 */
data class SearchResultRow(
    val id: String,
    val name: String,
    val detail: String?,
    val online: Boolean = false,
    val kind: String? = null,
    val brand: String? = null,
    val address: String? = null,
    val distanceMeters: Double? = null,
    val openState: SearchOpenState? = null,
    /** The category glyph, derived once from the exact index kind (T-0612). */
    val iconKey: SearchCategoryIconKey = SearchCategoryIconKey.Pin,
)

/**
 * The shell's category glyphs. Only kinds the shell can draw name one here;
 * every other kind uses [SearchCategoryIconKey.Pin], the existing pin.
 */
enum class SearchCategoryIconKey {
    Pin,
    Water,
    Street,
    Address,
    Pharmacy,
    Coffee,
    Park,
}

/**
 * One derivation from an exact index kind to a shell category glyph. A kind the
 * shell cannot draw falls back to the pin instead of inventing a glyph.
 */
fun searchCategoryIconKey(kind: String?): SearchCategoryIconKey =
    when (kind) {
        "amenity=drinking_water", "natural=spring", "man_made=water_well" -> {
            SearchCategoryIconKey.Water
        }

        "amenity=pharmacy", "healthcare=pharmacy", "shop=pharmacy" -> {
            SearchCategoryIconKey.Pharmacy
        }

        "amenity=cafe", "shop=cafe", "shop=coffee" -> {
            SearchCategoryIconKey.Coffee
        }

        "leisure=park", "leisure=garden", "leisure=nature_reserve", "landuse=forest", "natural=wood" -> {
            SearchCategoryIconKey.Park
        }

        else -> {
            when (kind?.substringBefore('=')) {
                "highway" -> SearchCategoryIconKey.Street
                "addr", "building" -> SearchCategoryIconKey.Address
                else -> SearchCategoryIconKey.Pin
            }
        }
    }

/**
 * Whether a place is open now, with the text already resolved for the language.
 * [change] says until when the state lasts; null when that is over a day away.
 */
data class SearchOpenState(
    val label: String,
    val isOpen: Boolean,
    val change: String? = null,
)

/** A row's open state from the place's card, or null when its hours are not known. */
fun searchOpenState(
    card: PlaceCard,
    strings: Strings,
    locale: Locale,
): SearchOpenState? {
    val open =
        when (card.openingState) {
            PlaceOpeningState.OPEN -> true
            PlaceOpeningState.CLOSED -> false
            PlaceOpeningState.UNKNOWN, null -> return null
        }
    val time = card.openingChangesAt?.format(DateTimeFormatter.ofPattern(OPEN_STATE_CLOCK, locale))
    return SearchOpenState(
        label = strings.resolve(if (open) "place_card_open" else "place_card_closed"),
        isOpen = open,
        change = time?.let { strings.resolve(if (open) "search_open_till" else "search_opens_at", listOf(it)) },
    )
}

private const val OPEN_STATE_CLOCK = "HH:mm"

/**
 * The kinds an empty field offers as one-tap searches. The tap types the
 * kind's own name, so the user sees which words find it.
 */
internal val SEARCH_QUICK_KINDS: List<String> =
    listOf(
        "amenity=pharmacy",
        "amenity=cafe",
        "amenity=drinking_water",
        "amenity=toilets",
        "shop=supermarket",
        "leisure=park",
    )

/** One map marker: the same result row's place, at its position and glyph. */
data class SearchMarker(
    val id: String,
    val position: GeoPoint,
    val iconKey: SearchCategoryIconKey = SearchCategoryIconKey.Pin,
)

/**
 * The two views of one result set. [rows] fills the list and [markers] draws on
 * the map; both are produced from the same [PlaceHit] list in one pass, so the
 * list and the markers cannot disagree about what a keystroke found.
 */
data class SearchResultView(
    val rows: List<SearchResultRow>,
    val markers: List<SearchMarker>,
)

/**
 * The one derivation from a provider result set to the screen (T-0203).
 *
 * Markers keep the provider order, so marker *n* belongs to row *n*. Styling
 * is a shell decision; nothing here reads a file or an index. [origin] is the
 * point a row's distance is measured from; without it a row has no distance
 * field rather than a guessed number. [openStates] holds the open state of each
 * hit whose hours are known, by hit id.
 */
fun searchResultView(
    hits: List<PlaceHit>,
    origin: GeoPoint? = null,
    openStates: Map<String, SearchOpenState> = emptyMap(),
): SearchResultView =
    SearchResultView(
        rows =
            hits.map { hit ->
                SearchResultRow(
                    id = hit.id,
                    name = hit.name,
                    detail =
                        hit.address?.takeIf { it.isNotBlank() }
                            ?: hit.brand?.takeIf { it.isNotBlank() },
                    online = hit.source == PlaceSource.ONLINE,
                    kind = hit.kind.takeIf { it.isNotBlank() },
                    brand = hit.brand?.takeIf { it.isNotBlank() },
                    address = hit.address?.takeIf { it.isNotBlank() },
                    distanceMeters = origin?.let { searchDistanceMeters(it, hit.position) },
                    openState = openStates[hit.id],
                    iconKey = searchCategoryIconKey(hit.kind),
                )
            },
        markers =
            hits.map { hit ->
                SearchMarker(
                    id = hit.id,
                    position = hit.position,
                    iconKey = searchCategoryIconKey(hit.kind),
                )
            },
    )

/**
 * The header's one subject: the exact kind when every row carries the same
 * non-blank one, or null for the generic result word. A kind is never guessed
 * from a name or a brand, so a mixed or untyped set stays generic.
 */
data class SearchResultCount(
    val count: Int,
    val kind: String? = null,
)

/** The header's subject, derived from the rows the screen actually draws. */
fun searchResultCount(rows: List<SearchResultRow>): SearchResultCount {
    val shared = rows.firstOrNull()?.kind?.takeIf { it.isNotBlank() } ?: return SearchResultCount(rows.size)
    return if (rows.all { it.kind == shared }) {
        SearchResultCount(rows.size, kind = shared)
    } else {
        SearchResultCount(rows.size)
    }
}

/**
 * The known kinds the header can name, with the plural string key that carries
 * both the count and the noun. A kind outside this table has no label in the
 * shell, so the header keeps the generic result word instead of inventing one.
 */
private val SEARCH_KIND_COUNT_KEYS =
    mapOf(
        "amenity=pharmacy" to "search_count_pharmacy",
        "shop=pharmacy" to "search_count_pharmacy",
        "amenity=cafe" to "search_count_cafe",
        "shop=cafe" to "search_count_cafe",
        "shop=supermarket" to "search_count_supermarket",
        "amenity=drinking_water" to "search_count_drinking_water",
        "natural=spring" to "search_count_drinking_water",
        "amenity=toilets" to "search_count_toilets",
        "amenity=shelter" to "search_count_shelter",
        "tourism=viewpoint" to "search_count_viewpoint",
        "tourism=camp_site" to "search_count_campsite",
        "tourism=picnic_site" to "search_count_picnic_site",
    )

/** The plural resource key for an exact index kind, or null when unknown. */
fun searchKindCountKey(kind: String?): String? = SEARCH_KIND_COUNT_KEYS[kind]

/** The IUGG mean Earth radius, the same constant the map and track geometry use. */
private const val EARTH_RADIUS_METERS = 6_371_008.8

/** Great-circle ground distance between two positions, in metres. */
fun searchDistanceMeters(
    from: GeoPoint,
    to: GeoPoint,
): Double {
    val fromLat = Math.toRadians(from.latitude)
    val toLat = Math.toRadians(to.latitude)
    val deltaLat = toLat - fromLat
    val deltaLon = Math.toRadians(to.longitude - from.longitude)
    val a =
        sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(fromLat) * cos(toLat) * sin(deltaLon / 2) * sin(deltaLon / 2)
    return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/**
 * The canon's one metadata line: a human-readable brand, then the address. An
 * exact index kind is a machine tag such as `amenity=cafe`, so it never appears
 * here; the header already names the category in plain words. Any machine tag
 * is dropped rather than printed, so no raw `=` key reaches the screen. A chain
 * store often has its brand as its name, so a part that repeats the name is
 * dropped too. Null
 * when neither field carries a human-readable value, so the screen never draws
 * an empty line.
 */
fun searchResultMetadata(row: SearchResultRow): String? =
    listOfNotNull(row.brand, row.address)
        .flatMap { it.split(METADATA_SEPARATOR) }
        .filter { it.isNotBlank() && !it.contains(MACHINE_TAG_SEPARATOR) && !it.equals(row.name.trim(), ignoreCase = true) }
        .distinctBy { it.lowercase() }
        .joinToString(METADATA_SEPARATOR)
        .takeIf { it.isNotBlank() }

private const val METADATA_SEPARATOR = " · "
private const val MACHINE_TAG_SEPARATOR = '='

/** The labels the screen draws, already resolved to the active language. */
data class SearchScreenLabels(
    val title: String,
    val hint: String,
    val close: String,
    val noMatches: String,
    val noneOpen: String = "",
    val notReady: String,
    val notReadyAction: String = "",
    val loading: String,
    val onlineOffSendsPosition: String = "",
    val onlineOffNoPosition: String = "",
    val onlineOnSendsPosition: String = "",
    val onlineOnNoPosition: String = "",
    val onlineEnable: String = "",
    val onlineDisable: String = "",
    val onlineBadge: String = "",
    val onlineStopped: String = "",
    val onlineStoppedWithOnline: String = "",
    val onlineStoppedNoResults: String = "",
    val positionAllow: String = "",
    val positionStop: String = "",
)

/** The action the online-search notice offers. */
enum class SearchOnlineAction {
    ENABLE,
    ALLOW_POSITION,
    STOP_POSITION,
}

/** The one line the search screen shows about online search and its action. */
data class SearchOnlineNotice(
    val text: String,
    val action: String?,
    val actionKind: SearchOnlineAction,
    val offAction: String? = null,
)

/**
 * What the screen says about online search (T-0212). With the switch off it
 * names exactly what enabling sends: always the query and the IP address, and
 * the map position only when the separate allowance is on. With the switch on
 * it names the source and the current position choice, and also offers to turn
 * the online feature off. The one-time prompt still only offers to enable it.
 */
fun searchOnlineNotice(
    labels: SearchScreenLabels,
    onlineEnabled: Boolean,
    positionAllowed: Boolean,
): SearchOnlineNotice =
    if (onlineEnabled) {
        SearchOnlineNotice(
            text = if (positionAllowed) labels.onlineOnSendsPosition else labels.onlineOnNoPosition,
            action = if (positionAllowed) labels.positionStop else labels.positionAllow,
            actionKind = if (positionAllowed) SearchOnlineAction.STOP_POSITION else SearchOnlineAction.ALLOW_POSITION,
            offAction = labels.onlineDisable,
        )
    } else {
        SearchOnlineNotice(
            text = if (positionAllowed) labels.onlineOffSendsPosition else labels.onlineOffNoPosition,
            action = labels.onlineEnable,
            actionKind = SearchOnlineAction.ENABLE,
        )
    }

/** The action the no-index line offers: the one entry point to map downloads. */
enum class SearchNotReadyAction {
    OPEN_DOWNLOADS,
}

/**
 * What a fresh install sees when no offline index is mounted: why the search
 * needs a map region, and the one action that takes the user to Downloads.
 */
data class SearchNotReadyNotice(
    val explanation: String,
    val action: String,
    val actionKind: SearchNotReadyAction,
)

/** The no-index line and its action, both from the screen's bundles. */
fun searchNotReadyNotice(labels: SearchScreenLabels): SearchNotReadyNotice =
    SearchNotReadyNotice(
        explanation = labels.notReady,
        action = labels.notReadyAction,
        actionKind = SearchNotReadyAction.OPEN_DOWNLOADS,
    )

/**
 * Sends the no-index action to the callback that opens Downloads. Kept pure so
 * a JVM test pins which callback the offered action calls.
 */
fun runNotReadyAction(
    action: SearchNotReadyAction,
    onOpenDownloads: () -> Unit,
) {
    when (action) {
        SearchNotReadyAction.OPEN_DOWNLOADS -> onOpenDownloads()
    }
}

/** One keystroke's worth of screen content: the labels, the rows and the state line. */
data class SearchScreenContent(
    val labels: SearchScreenLabels,
    val rows: List<SearchResultRow>,
    val markers: List<SearchMarker>,
    val message: String?,
    val loading: Boolean,
    /** The count the header and the Show-on-map chip name; zero draws neither. */
    val count: Int = rows.size,
    val online: SearchOnlineNotice? = null,
    val notReady: SearchNotReadyNotice? = null,
) {
    /** Whether the results card has anything to show. */
    val hasList: Boolean get() = rows.isNotEmpty() || loading || message != null || notReady != null
}

/**
 * Turns the newest result set and the session flags into what the screen draws.
 * A blank field draws nothing below it; a failure explains the missing index
 * and offers Downloads instead of pretending there are no matches.
 *
 * A switch that stopped the online half adds a line about it, but never changes
 * a row's source: [SearchResultRow.online] remains the only mark of an online
 * hit, so an offline row is never presented as online (T-0616).
 *
 * With [openNow] the caller has kept only the open places in [hits], so an empty
 * list says that none is open, not that nothing matched.
 */
fun searchScreenContent(
    hits: List<PlaceHit>,
    query: String,
    loading: Boolean,
    failed: Boolean,
    labels: SearchScreenLabels,
    online: SearchOnlineNotice? = null,
    onlineStopped: Boolean = false,
    origin: GeoPoint? = null,
    openStates: Map<String, SearchOpenState> = emptyMap(),
    openNow: Boolean = false,
): SearchScreenContent {
    val view = searchResultView(hits, origin = origin, openStates = openStates)
    val message =
        when {
            failed -> null
            onlineStopped && view.rows.isEmpty() -> labels.onlineStoppedNoResults
            onlineStopped && view.rows.any { it.online } -> labels.onlineStoppedWithOnline
            onlineStopped -> labels.onlineStopped
            loading && view.rows.isEmpty() -> null
            query.isBlank() -> null
            view.rows.isEmpty() -> if (openNow) labels.noneOpen else labels.noMatches
            else -> null
        }
    return SearchScreenContent(
        labels = labels,
        rows = view.rows,
        markers = view.markers,
        message = message,
        loading = loading,
        online = online,
        notReady = if (failed) searchNotReadyNotice(labels) else null,
    )
}
