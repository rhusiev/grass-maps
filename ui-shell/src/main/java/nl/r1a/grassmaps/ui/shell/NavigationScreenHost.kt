@file:Suppress("ktlint:standard:function-naming")

package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertGlyph
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertSwitches
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertTone
import nl.r1a.grassmaps.plugin.ui.api.NavigationCameraSwitches
import nl.r1a.grassmaps.plugin.ui.api.NavigationReadout
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenAlert
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenColors
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenState
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenStatus
import nl.r1a.grassmaps.plugin.ui.api.NavigationTripSummary
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.alertOutline
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import nl.r1a.grassmaps.plugin.ui.api.floatingSurface
import nl.r1a.grassmaps.plugin.ui.api.sheetSurface
import nl.r1a.grassmaps.plugin.ui.api.shellColors
import nl.r1a.grassmaps.plugin.ui.api.switchOutline

private const val SCREEN_EDGE_DP = 10
private const val BAR_EDGE_DP = 12
internal const val NAV_BAR_MIN_HEIGHT_DP = 58
internal const val NAV_TARGET_MIN_DP = 48
private const val BAR_BOTTOM_DP = 12
internal const val NAV_BAR_CORNER_DP = 29
private const val CHIP_CORNER_DP = 18
private const val CHIP_HEIGHT_DP = 36
private const val CHIP_PADDING_HORIZONTAL_DP = 11
private const val ALERT_CHIP_TINT_ALPHA = 0.16f

// A pill's one word shrinks at a large font instead of breaking in the middle.
private const val PILL_MIN_FONT_SP = 8

/** Above it End leaves too little room for Resume at its own width, so the two share the bar. */
private const val END_OWN_WIDTH_MAX_FONT_SCALE = 1.3f
private const val END_CORNER_DP = 20
private const val DONE_HEIGHT_DP = 52
private const val ROUND_BUTTON_DP = 40
private const val EXPAND_BUTTON_DP = 48
private const val RECENTRE_DP = 52
private const val SHEET_CORNER_DP = 22
private const val SHEET_PADDING_DP = 16
private const val SHEET_CARD_GAP_DP = 8
private const val CHIP_GAP_DP = 7
private const val CHIP_TEXT_VERTICAL_DP = 4
private const val STOP_NAME_MAX_LINES = 2
private const val SHEET_HANDLE_WIDTH_DP = 36
private const val SHEET_HANDLE_HEIGHT_DP = 4
private const val SPEED_TILE_CORNER_DP = 14
private const val SPEED_VALUE_SP = 21f
private const val SPEED_UNIT_SP = 12.5f
private const val SPEED_UNIT_GAP_DP = 2
private const val SWITCH_WIDTH_DP = 44
private const val SWITCH_HEIGHT_DP = 26
private const val SWITCH_KNOB_DP = 20
private const val BANNER_CORNER_DP = 16
private const val DASH = "–"

/** Long enough for a screen reader to take the text; chosen. */
private const val ANNOUNCEMENT_MILLIS = 2_000L

/**
 * The navigation screen (T-0320): the turn card at the top, the next-stop and
 * speed readouts, the alert banners, the End/ETA/expand bar and the expanded
 * trip, camera and alert sheets.
 *
 * The host draws a [state] it is given and never reads the follower, the clock,
 * the camera or an alert stream itself. The app derives the state once per
 * published navigation state and owns every action. The turn card is a slot so
 * `plugins/guidance-ui` keeps the read-only card it owns; the shell keeps the
 * bar, the sheet and the controls.
 *
 * [sheet] is controlled: the host reports a change through [onSheetChange] and
 * draws the sheet it is given, so a test can reach every control without a
 * gesture. [dark] selects the round 5 dark tokens; the app passes the system
 * theme.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun NavigationScreenHost(
    state: NavigationScreenState,
    strings: Strings,
    sheet: NavigationSheet,
    dark: Boolean,
    turnCard: @Composable (Modifier) -> Unit,
    onSheetChange: (NavigationSheet) -> Unit,
    onEnd: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDone: () -> Unit,
    onRecentre: () -> Unit,
    onCameraAutoZoom: (Boolean) -> Unit,
    onCameraAutoCentre: (Boolean) -> Unit,
    onCameraTilt: (Boolean) -> Unit,
    onAlertSwitch: (NavigationAlertSwitch, Boolean) -> Unit,
    onResetToProfile: () -> Unit,
    onOpenAlerts: () -> Unit,
    modifier: Modifier = Modifier,
    announcement: NavigationAnnouncement? = null,
) {
    val colors = shellColors(dark)
    val controls = navigationControls(state, sheet)
    var turnCardHeightPx by remember { mutableIntStateOf(0) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = SCREEN_EDGE_DP.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TurnCardSlot(
                text = repeatedAnnouncement(state, strings)?.text.orEmpty(),
                announcement = announcement,
                modifier = Modifier.onSizeChanged { turnCardHeightPx = it.height },
                content = { modifier -> turnCard(modifier) },
            )
            if (state.status != NavigationScreenStatus.Arrived) {
                ReadoutRow(state.readout, state.speedUnit, strings, colors)
                AlertBanners(state.alerts.take(MAX_BANNERS), colors)
            }
        }
        if (sheet == NavigationSheet.Collapsed || state.status == NavigationScreenStatus.Arrived) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding(),
                horizontalAlignment = Alignment.End,
            ) {
                if (NavigationControl.Recentre in controls && sheet == NavigationSheet.Collapsed) {
                    RecentreButton(
                        buttonLabel = strings.resolve(NavigationScreenStrings.RECENTER),
                        colors = colors,
                        onClick = onRecentre,
                        modifier = Modifier.padding(end = 14.dp, bottom = 12.dp),
                    )
                }
                Bar(
                    state = state,
                    strings = strings,
                    colors = colors,
                    controls = controls,
                    onEnd = onEnd,
                    onResume = onResume,
                    onDone = onDone,
                    onExpand = { onSheetChange(NavigationSheet.Trip) },
                    modifier =
                        Modifier
                            .padding(horizontal = BAR_EDGE_DP.dp, vertical = BAR_BOTTOM_DP.dp)
                            .reportsBottomChrome(),
                )
            }
        } else {
            SheetRegion(turnCardHeightPx) {
                val sheetModifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .reportsBottomChrome()
                if (sheet == NavigationSheet.Trip) {
                    TripSheet(
                        state = state,
                        strings = strings,
                        colors = colors,
                        controls = controls,
                        onEnd = onEnd,
                        onPause = onPause,
                        onResume = onResume,
                        onCollapse = { onSheetChange(NavigationSheet.Collapsed) },
                        onCamera = { onSheetChange(NavigationSheet.Settings) },
                        onAlerts = onOpenAlerts,
                        modifier = sheetModifier,
                    )
                } else {
                    SettingsSheet(
                        state = state,
                        strings = strings,
                        colors = colors,
                        controls = controls,
                        onBack = { onSheetChange(NavigationSheet.Trip) },
                        onReset = onResetToProfile,
                        onCameraAutoZoom = onCameraAutoZoom,
                        onCameraAutoCentre = onCameraAutoCentre,
                        onCameraTilt = onCameraTilt,
                        onAlertSwitch = onAlertSwitch,
                        modifier = sheetModifier,
                    )
                }
            }
        }
    }
}

/**
 * The area under a turn card [turnCardHeightPx] tall. An open sheet lives here,
 * so at a large font scale it scrolls its rows instead of covering the next
 * turn and its street name.
 */
@Composable
private fun SheetRegion(
    turnCardHeightPx: Int,
    content: @Composable BoxScope.() -> Unit,
) {
    val turnCardHeight = with(LocalDensity.current) { turnCardHeightPx.toDp() }
    Box(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = turnCardHeight + SHEET_CARD_GAP_DP.dp),
        content = content,
    )
}

/**
 * The turn card as one spoken node.
 *
 * The card is a status read-out, not a set of controls, so a screen reader reads
 * it as one [text], always with the distance on the card. That text changes on
 * most fixes, so a live region of its own speaks the [announcement]: the
 * instruction once per turn, the off-route state assertively, the arrival
 * politely. The region empties itself after that, because the words age.
 */
@Composable
private fun TurnCardSlot(
    text: String,
    announcement: NavigationAnnouncement?,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    var spoken by remember { mutableStateOf("") }
    LaunchedEffect(announcement) {
        spoken = announcement?.text.orEmpty()
        delay(ANNOUNCEMENT_MILLIS)
        spoken = ""
    }
    Box(modifier = modifier.fillMaxWidth()) {
        Box(Modifier.clearAndSetSemantics { contentDescription = text }) { content(Modifier.fillMaxWidth()) }
        Box(
            Modifier.size(1.dp).semantics {
                contentDescription = spoken
                liveRegion = if (announcement?.urgent == true) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        )
    }
}

@Composable
private fun ReadoutRow(
    readout: NavigationReadout,
    speedUnit: String,
    strings: Strings,
    colors: ShellColors,
) {
    // The speed chip is measured first and never wraps. The stop chip takes what
    // is left: a name that does not fit beside the distance moves to its own line.
    val hasStop = readout.stopDistance != null || readout.stopName != null
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (hasStop) Arrangement.SpaceBetween else Arrangement.End,
    ) {
        if (hasStop) {
            val stop = listOfNotNull(readout.stopDistance, readout.stopTime).joinToString(" · ")
            Row(
                modifier = Modifier.weight(1f, fill = false).padding(end = 7.dp).then(glassChip(colors)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                ShellIcon(ShellIcons.Via, colors.accent, Modifier.size(14.dp))
                StopText(stop, readout.stopName, colors)
            }
        }
        Row(
            modifier = glassChip(colors),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ShellIcon(ShellIcons.Speed, colors.muted, Modifier.size(14.dp))
            BasicText(
                text = readout.speed ?: DASH,
                style = TextStyle(color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                softWrap = false,
            )
            BasicText(
                text = speedUnit,
                style = TextStyle(color = colors.muted, fontSize = 12.sp),
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopText(
    distanceAndTime: String,
    name: String?,
    colors: ShellColors,
) {
    FlowRow(
        modifier = Modifier.padding(vertical = CHIP_TEXT_VERTICAL_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
    ) {
        BasicText(
            text = distanceAndTime,
            style = TextStyle(color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            softWrap = false,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        name?.let {
            BasicText(
                text = it,
                style = TextStyle(color = colors.muted, fontSize = 12.sp),
                maxLines = STOP_NAME_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
private fun AlertBanners(
    alerts: List<NavigationScreenAlert>,
    colors: ShellColors,
) {
    if (alerts.isEmpty()) {
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Banner(alerts.first(), slim = false, colors = colors)
        if (alerts.size > 1) {
            Banner(alerts[1], slim = true, colors = colors)
        }
    }
}

@Composable
private fun Banner(
    alert: NavigationScreenAlert,
    slim: Boolean,
    colors: ShellColors,
) {
    val warning = alert.tone == NavigationAlertTone.Warning
    // The warning card takes the round 9 tokens; round 9 draws no dark info
    // banner, so an info banner keeps the light card in both themes.
    val background = if (warning) colors.warning.surface else Color(NavigationScreenColors.INFO_BG)
    val line = if (warning) colors.warning.border else Color(NavigationScreenColors.INFO_LINE)
    val ink = if (warning) colors.warning.title else Color(NavigationScreenColors.INFO_INK)
    val sub = if (warning) colors.warning.text else Color(NavigationScreenColors.INFO_SUB)
    val bannerShape = RoundedCornerShape(BANNER_CORNER_DP.dp)
    val bannerEdge =
        if (warning) {
            Modifier.floatingSurface(colors, bannerShape).alertOutline(colors, bannerShape)
        } else {
            Modifier.floatingSurface(colors, bannerShape)
        }
    if (slim) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(bannerEdge)
                    .background(background, RoundedCornerShape(BANNER_CORNER_DP.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShellIcon(alertIcon(alert.glyph), ink, Modifier.size(15.dp))
            BasicText(
                text = alert.title,
                style = TextStyle(color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
            )
            alert.detail?.let { detail ->
                Spacer(Modifier.weight(1f))
                BasicText(text = detail, style = TextStyle(color = sub, fontSize = 12.5.sp))
            }
        }
        return
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(bannerEdge)
                .background(background, RoundedCornerShape(BANNER_CORNER_DP.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(34.dp)
                    .background(line.copy(alpha = 0.2f), RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ShellIcon(alertIcon(alert.glyph), ink, Modifier.size(18.dp))
        }
        Column {
            BasicText(
                text = alert.title,
                style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            )
            alert.detail?.let { detail ->
                BasicText(text = detail, style = TextStyle(color = sub, fontSize = 12.5.sp))
            }
        }
    }
}

@Composable
private fun Bar(
    state: NavigationScreenState,
    strings: Strings,
    colors: ShellColors,
    controls: Set<NavigationControl>,
    onEnd: () -> Unit,
    onResume: () -> Unit,
    onDone: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = NAV_BAR_MIN_HEIGHT_DP.dp)
                .floatingSurface(colors, RoundedCornerShape(NAV_BAR_CORNER_DP.dp))
                .background(colors.surface, RoundedCornerShape(NAV_BAR_CORNER_DP.dp))
                .padding(horizontal = 7.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (NavigationControl.Done in controls) {
            PrimaryPill(
                label = strings.resolve(NavigationScreenStrings.DONE),
                icon = ShellIcons.Check,
                background = colors.accent,
                ink = colors.onAccent,
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().heightIn(min = DONE_HEIGHT_DP.dp),
            )
            return@Box
        }
        val shareWidth =
            NavigationControl.Resume in controls && LocalDensity.current.fontScale > END_OWN_WIDTH_MAX_FONT_SCALE
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (NavigationControl.End in controls) {
                EndPill(
                    label = strings.resolve(NavigationScreenStrings.END),
                    colors = colors,
                    onClick = onEnd,
                    modifier = if (shareWidth) Modifier.weight(1f) else Modifier,
                )
            }
            if (NavigationControl.Resume in controls) {
                PrimaryPill(
                    label = strings.resolve(NavigationScreenStrings.RESUME),
                    icon = ShellIcons.Play,
                    background = colors.accent,
                    ink = colors.onAccent,
                    onClick = onResume,
                    modifier = Modifier.weight(1f).heightIn(min = NAV_TARGET_MIN_DP.dp),
                )
            } else {
                Eta(state, colors, Modifier.weight(1f))
            }
            RoundButton(
                icon = ShellIcons.ChevronUp,
                description = strings.resolve(NavigationScreenStrings.EXPAND),
                colors = colors,
                onClick = onExpand,
                size = EXPAND_BUTTON_DP,
            )
        }
    }
}

@Composable
private fun Eta(
    state: NavigationScreenState,
    colors: ShellColors,
    modifier: Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            text = state.trip.remainingTime,
            style =
                TextStyle(
                    // Off the route these are its last numbers, not live ones.
                    color = if (state.status == NavigationScreenStatus.OffRoute) colors.muted else colors.accent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        BasicText(
            text =
                state.trip.arrivalTime?.let { arrival -> "${state.trip.remainingDistance} · $arrival" }
                    ?: state.trip.remainingDistance,
            style = TextStyle(color = colors.muted, fontSize = 13.5.sp),
        )
    }
}

@Composable
private fun TripSheet(
    state: NavigationScreenState,
    strings: Strings,
    colors: ShellColors,
    controls: Set<NavigationControl>,
    onEnd: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCollapse: () -> Unit,
    onCamera: () -> Unit,
    onAlerts: () -> Unit,
    modifier: Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .sheetSurface(RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp))
                .background(
                    colors.surface,
                    RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp),
                ).padding(horizontal = SHEET_PADDING_DP.dp)
                .focusRequester(focusRequester)
                .focusTarget()
                .semantics { paneTitle = strings.resolve(NavigationScreenStrings.THIS_TRIP) },
    ) {
        SheetHandle(colors)
        val scrollState = rememberScrollState()
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .sheetScrollIndicator(scrollState, colors)
                    .verticalScroll(scrollState),
        ) {
            TripSheetRows(state, strings, colors, controls, onCamera, onAlerts)
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (NavigationControl.End in controls) {
                EndPill(
                    label = strings.resolve(NavigationScreenStrings.END),
                    colors = colors,
                    onClick = onEnd,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                )
            }
            PrimaryPill(
                label =
                    strings.resolve(
                        if (NavigationControl.Resume in controls) {
                            NavigationScreenStrings.RESUME
                        } else {
                            NavigationScreenStrings.PAUSE
                        },
                    ),
                icon = if (NavigationControl.Resume in controls) ShellIcons.Play else ShellIcons.Pause,
                background = if (NavigationControl.Resume in controls) colors.accent else colors.soft,
                ink = if (NavigationControl.Resume in controls) colors.onAccent else colors.ink,
                onClick = if (NavigationControl.Resume in controls) onResume else onPause,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp),
            )
            RoundButton(
                icon = ShellIcons.ChevronDown,
                description = strings.resolve(NavigationScreenStrings.COLLAPSE),
                colors = colors,
                onClick = onCollapse,
                size = 40,
            )
        }
    }
}

/** The trip sheet's scrolling rows; its actions stay pinned below them. */
@Composable
private fun TripSheetRows(
    state: NavigationScreenState,
    strings: Strings,
    colors: ShellColors,
    controls: Set<NavigationControl>,
    onCamera: () -> Unit,
    onAlerts: () -> Unit,
) {
    val live = state.status != NavigationScreenStatus.OffRoute
    TripRow(
        icon = ShellIcons.Flag,
        title = state.trip.destination,
        detail = TripDetail(state.trip, strings),
        trailing = state.trip.remainingTime,
        colors = colors,
        live = live,
    )
    state.readout.stopName?.let { name ->
        TripRow(
            icon = ShellIcons.Via,
            // A stop without a name is already called "Next stop".
            title =
                if (name == strings.resolve(NavigationScreenStrings.NEXT_STOP_NAME)) {
                    name
                } else {
                    strings.resolve(NavigationScreenStrings.NEXT_STOP, listOf(name))
                },
            detail = state.readout.stopDistance,
            trailing = state.readout.stopTime,
            colors = colors,
            live = live,
        )
    }
    Spacer(Modifier.height(8.dp))
    SpeedTiles(state.trip, state.speedUnit, strings, colors)
    Spacer(Modifier.height(10.dp))
    // Round 8 moves the camera switches to the profile editor's "While
    // navigating" row. That editor does not exist yet, so this sheet is
    // their interim home. They are two rows now: the alerts row opens the
    // profile alerts page and the camera row keeps the old sheet.
    if (NavigationControl.Camera in controls) {
        SheetEntryRow(
            icon = ShellIcons.Tune,
            title = strings.resolve(NavigationScreenStrings.CAMERA),
            detail = CameraTripDetail(state, strings),
            colors = colors,
            onClick = onCamera,
        )
    }
    if (NavigationControl.Alerts in controls) {
        SheetEntryRow(
            icon = ShellIcons.Bell,
            title = strings.resolve(NavigationScreenStrings.ALERTS),
            detail = AlertsTripDetail(state, strings),
            colors = colors,
            onClick = onAlerts,
        )
    }
}

@Composable
private fun SheetEntryRow(
    icon: ImageVector,
    title: String,
    detail: String,
    colors: ShellColors,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShellIcon(icon, colors.muted, Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = colors.ink, fontSize = 14.5.sp),
            )
            BasicText(
                text = detail,
                style = TextStyle(color = colors.muted, fontSize = 12.sp),
            )
        }
        ShellIcon(ShellIcons.ChevronRight, colors.muted, Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSheet(
    state: NavigationScreenState,
    strings: Strings,
    colors: ShellColors,
    controls: Set<NavigationControl>,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onCameraAutoZoom: (Boolean) -> Unit,
    onCameraAutoCentre: (Boolean) -> Unit,
    onCameraTilt: (Boolean) -> Unit,
    onAlertSwitch: (NavigationAlertSwitch, Boolean) -> Unit,
    modifier: Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .sheetSurface(RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp))
                .background(
                    colors.surface,
                    RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp),
                ).padding(horizontal = SHEET_PADDING_DP.dp)
                .focusRequester(focusRequester)
                .focusTarget()
                .semantics {
                    paneTitle = strings.resolve(NavigationScreenStrings.SETTINGS_PANE)
                },
    ) {
        SheetHandle(colors)
        val scrollState = rememberScrollState()
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .sheetScrollIndicator(scrollState, colors)
                    .verticalScroll(scrollState),
        ) {
            // Round 8 puts these camera switches in the profile editor's "While
            // navigating" row; that editor does not exist yet, so this sheet stays
            // their interim home and keeps the camera and alert controls it had.
            BasicText(
                text = strings.resolve(NavigationScreenStrings.CAMERA_AND_ALERTS),
                style = TextStyle(color = colors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold),
            )
            BasicText(
                text = strings.resolve(NavigationScreenStrings.SETTINGS_SUBTITLE, listOf(state.trip.profile)),
                style = TextStyle(color = colors.muted, fontSize = 12.5.sp),
            )
            SectionLabel(strings.resolve(NavigationScreenStrings.CAMERA), colors)
            SwitchRow(
                icon = ShellIcons.Search,
                label = strings.resolve(NavigationScreenStrings.AUTO_ZOOM),
                detail = strings.resolve(NavigationScreenStrings.AUTO_ZOOM_DETAIL),
                checked = state.camera.autoZoom,
                colors = colors,
                control = NavigationControl.AutoZoom,
                controls = controls,
                onChange = onCameraAutoZoom,
            )
            SwitchRow(
                icon = ShellIcons.Locate,
                label = strings.resolve(NavigationScreenStrings.AUTO_CENTRE),
                detail = strings.resolve(NavigationScreenStrings.AUTO_CENTRE_DETAIL),
                checked = state.camera.autoCentre,
                colors = colors,
                control = NavigationControl.AutoCentre,
                controls = controls,
                onChange = onCameraAutoCentre,
            )
            SwitchRow(
                icon = ShellIcons.Tilt3d,
                label = strings.resolve(NavigationScreenStrings.THREE_D),
                detail = strings.resolve(NavigationScreenStrings.THREE_D_DETAIL),
                checked = state.camera.tilt,
                colors = colors,
                control = NavigationControl.Tilt,
                controls = controls,
                onChange = onCameraTilt,
            )
            SectionLabel(alertSectionLabel(state.alertSwitches, strings), colors)
            AlertChips(
                state = state,
                strings = strings,
                colors = colors,
                controls = controls,
                onChange = onAlertSwitch,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoundButton(
                icon = ShellIcons.ChevronLeft,
                description = strings.resolve(NavigationScreenStrings.BACK),
                colors = colors,
                onClick = onBack,
                size = 50,
            )
            if (NavigationControl.ResetToProfile in controls) {
                PrimaryPill(
                    label = strings.resolve(NavigationScreenStrings.RESET),
                    icon = null,
                    background = colors.soft,
                    ink = colors.ink,
                    onClick = onReset,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                )
            }
        }
    }
}

/** One end of the trip. Off the route [trailing] is the last time known, not a [live] one. */
@Composable
private fun TripRow(
    icon: ImageVector,
    title: String,
    detail: String?,
    trailing: String?,
    colors: ShellColors,
    live: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShellIcon(icon, colors.accent, Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            )
            detail?.let {
                BasicText(text = it, style = TextStyle(color = colors.muted, fontSize = 12.sp))
            }
        }
        trailing?.let {
            BasicText(
                text = it,
                style = TextStyle(color = if (live) colors.ink else colors.muted, fontSize = 18.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun SpeedTiles(
    trip: NavigationTripSummary,
    speedUnit: String,
    strings: Strings,
    colors: ShellColors,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpeedTile(strings.resolve(NavigationScreenStrings.SPEED_AVERAGE), trip.speedAverage, speedUnit, colors, Modifier.weight(1f))
        SpeedTile(strings.resolve(NavigationScreenStrings.SPEED_MAX), trip.speedMax, speedUnit, colors, Modifier.weight(1f))
    }
}

@Composable
private fun SpeedTile(
    label: String,
    value: String?,
    speedUnit: String,
    colors: ShellColors,
    modifier: Modifier,
) {
    Column(
        modifier =
            modifier
                .background(colors.soft, RoundedCornerShape(SPEED_TILE_CORNER_DP.dp))
                .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        BasicText(text = label, style = TextStyle(color = colors.muted, fontSize = 11.5.sp))
        SpeedValue(value ?: DASH, speedUnit, colors)
    }
}

/**
 * A speed and its unit. The unit never breaks inside itself ("km/" over "h"
 * at font 2.0): it stays on the number's line when it fits, drops below it
 * whole when it does not, and shrinks only when even a whole line is too narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedValue(
    value: String,
    unit: String,
    colors: ShellColors,
) {
    var availablePx by remember { mutableIntStateOf(0) }
    val measurer = rememberTextMeasurer()
    val unitStyle = TextStyle(color = colors.muted, fontSize = SPEED_UNIT_SP.sp, fontWeight = FontWeight.SemiBold)
    val unitSp = fitFontSp(availablePx, SPEED_UNIT_SP) { sp -> measurer.measure(unit, unitStyle.copy(fontSize = sp.sp)).size.width }
    FlowRow(
        modifier = Modifier.fillMaxWidth().onSizeChanged { availablePx = it.width },
        horizontalArrangement = Arrangement.spacedBy(SPEED_UNIT_GAP_DP.dp),
    ) {
        BasicText(
            text = value,
            style = TextStyle(color = colors.ink, fontSize = SPEED_VALUE_SP.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.alignByBaseline(),
        )
        BasicText(
            text = unit,
            style = unitStyle.copy(fontSize = unitSp.sp),
            softWrap = false,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertChips(
    state: NavigationScreenState,
    strings: Strings,
    colors: ShellColors,
    controls: Set<NavigationControl>,
    onChange: (NavigationAlertSwitch, Boolean) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NavigationAlertSwitch.entries.forEach { switch ->
            if (alertControl(switch) !in controls) {
                return@forEach
            }
            val on = state.alertSwitchEnabled(switch)
            val shape = RoundedCornerShape(CHIP_CORNER_DP.dp)
            Box(
                modifier =
                    Modifier
                        .heightIn(min = NAV_TARGET_MIN_DP.dp)
                        .background(
                            if (on) colors.accent.copy(alpha = ALERT_CHIP_TINT_ALPHA) else colors.soft,
                            shape,
                        ).chipOutline(colors, shape, selection = if (on) colors.accent else null)
                        .toggleable(value = on, role = Role.Switch) { onChange(switch, !on) }
                        .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = strings.resolve(alertSwitchLabel(switch)),
                    style =
                        TextStyle(
                            color = if (on) colors.accent else colors.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    label: String,
    detail: String,
    checked: Boolean,
    colors: ShellColors,
    control: NavigationControl,
    controls: Set<NavigationControl>,
    onChange: (Boolean) -> Unit,
) {
    if (control !in controls) {
        return
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch) { onChange(!checked) }
                .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShellIcon(icon, colors.muted, Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(text = label, style = TextStyle(color = colors.ink, fontSize = 14.5.sp))
            BasicText(text = detail, style = TextStyle(color = colors.muted, fontSize = 12.sp))
        }
        Switch(checked, colors)
    }
}

@Composable
private fun Switch(
    checked: Boolean,
    colors: ShellColors,
) {
    val shape = RoundedCornerShape(SWITCH_HEIGHT_DP.dp)
    Box(
        modifier =
            Modifier
                .width(SWITCH_WIDTH_DP.dp)
                .height(SWITCH_HEIGHT_DP.dp)
                .background(
                    if (checked) colors.accent else colors.soft,
                    shape,
                ).switchOutline(colors, checked, shape)
                .padding(horizontal = 3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .size(SWITCH_KNOB_DP.dp)
                    .background(if (checked) colors.onAccent else colors.faint, RoundedCornerShape(SWITCH_KNOB_DP.dp)),
        )
    }
}

@Composable
private fun SectionLabel(
    text: String,
    colors: ShellColors,
) {
    BasicText(
        text = text.uppercase(),
        modifier = Modifier.padding(top = 14.dp, bottom = 5.dp),
        style =
            TextStyle(
                color = colors.muted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            ),
    )
}

@Composable
private fun ColumnScope.SheetHandle(colors: ShellColors) {
    Box(
        modifier =
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 9.dp, bottom = 10.dp)
                .width(SHEET_HANDLE_WIDTH_DP.dp)
                .height(SHEET_HANDLE_HEIGHT_DP.dp)
                .background(colors.handle, RoundedCornerShape(2.dp)),
    )
}

@Composable
private fun EndPill(
    label: String,
    colors: ShellColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(END_CORNER_DP.dp)
    Row(
        modifier =
            modifier
                .heightIn(min = NAV_TARGET_MIN_DP.dp)
                .background(colors.dangerSoft, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShellIcon(ShellIcons.Close, colors.danger, Modifier.size(18.dp))
        BasicText(
            text = label,
            style = TextStyle(color = colors.danger, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = PILL_MIN_FONT_SP.sp, maxFontSize = 15.sp),
        )
    }
}

@Composable
private fun PrimaryPill(
    label: String,
    icon: ImageVector?,
    background: Color,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(25.dp)
    Row(
        modifier =
            modifier
                .background(background, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            ShellIcon(icon, ink, Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        BasicText(
            text = label,
            style = TextStyle(color = ink, fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = PILL_MIN_FONT_SP.sp, maxFontSize = 15.5.sp),
        )
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    colors: ShellColors,
    onClick: () -> Unit,
    size: Int = ROUND_BUTTON_DP,
) {
    Box(
        modifier =
            Modifier
                .size(size.dp)
                .background(colors.soft, RoundedCornerShape((size / 2).dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon, colors.ink, Modifier.size((if (size >= RECENTRE_DP) 24 else 22).dp))
    }
}

@Composable
private fun RecentreButton(
    buttonLabel: String,
    colors: ShellColors,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier =
            modifier
                .size(RECENTRE_DP.dp)
                .floatingSurface(colors, RoundedCornerShape((RECENTRE_DP / 2).dp))
                .background(colors.surface, RoundedCornerShape((RECENTRE_DP / 2).dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = buttonLabel },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(ShellIcons.Locate, colors.accent, Modifier.size(24.dp))
    }
}

private fun glassChip(colors: ShellColors): Modifier =
    Modifier
        .heightIn(min = CHIP_HEIGHT_DP.dp)
        .sheetSurface(RoundedCornerShape(CHIP_CORNER_DP.dp))
        .background(colors.glass, RoundedCornerShape(CHIP_CORNER_DP.dp))
        .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp)

private fun alertIcon(glyph: NavigationAlertGlyph): ImageVector =
    when (glyph) {
        NavigationAlertGlyph.Crossing -> ShellIcons.Crossing
        NavigationAlertGlyph.Tunnel -> ShellIcons.Tunnel
        NavigationAlertGlyph.Hazard -> ShellIcons.Warning
        NavigationAlertGlyph.Ford -> ShellIcons.Drop
        NavigationAlertGlyph.Reroute -> ShellIcons.Reroute
        NavigationAlertGlyph.Signal -> ShellIcons.SignalOff
        NavigationAlertGlyph.Arrival -> ShellIcons.Flag
        NavigationAlertGlyph.Place -> ShellIcons.Pin
    }

private fun TripDetail(
    trip: NavigationTripSummary,
    strings: Strings,
): String =
    trip.arrivalTime?.let { arrival ->
        strings.resolve(NavigationScreenStrings.TRIP_LEFT, listOf(trip.remainingDistance, arrival))
    } ?: strings.resolve(NavigationScreenStrings.TRIP_LEFT_NO_ARRIVAL, listOf(trip.remainingDistance))

private fun CameraTripDetail(
    state: NavigationScreenState,
    strings: Strings,
): String {
    val allOn =
        state.camera == NavigationCameraSwitches(autoZoom = true, autoCentre = true, tilt = true)
    return strings.resolve(
        if (allOn) {
            NavigationScreenStrings.CAMERA_SUMMARY_ALL_ON
        } else {
            NavigationScreenStrings.CAMERA_SUMMARY_CUSTOM
        },
    )
}

private fun AlertsTripDetail(
    state: NavigationScreenState,
    strings: Strings,
): String =
    strings.resolve(
        if (state.alertSwitches.enabledCount == 0) {
            NavigationScreenStrings.ALERTS_SUMMARY_OFF
        } else {
            NavigationScreenStrings.ALERTS_SUMMARY_ON
        },
    )

private fun alertSectionLabel(
    switches: NavigationAlertSwitches,
    strings: Strings,
): String =
    if (switches.enabledCount == 0) {
        strings.resolve(NavigationScreenStrings.ALERTS_ALL_OFF)
    } else {
        strings.resolve(NavigationScreenStrings.ALERTS_ON, listOf(switches.enabledCount.toString()))
    }

/** The two banners the round 5 screen allows: one full and one slim. */
private const val MAX_BANNERS = 2
