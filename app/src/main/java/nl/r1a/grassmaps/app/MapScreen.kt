package nl.r1a.grassmaps.app

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.alerts.AlertKind
import nl.r1a.grassmaps.core.services.AndroidStrings
import nl.r1a.grassmaps.core.services.AppThemeChoice
import nl.r1a.grassmaps.core.services.MapControlCommands
import nl.r1a.grassmaps.core.services.NightMapMode
import nl.r1a.grassmaps.core.services.QuickAccessButton
import nl.r1a.grassmaps.core.services.ScreenEffectsController
import nl.r1a.grassmaps.core.services.ScreenSettings
import nl.r1a.grassmaps.core.services.ScreenSettingsPageState
import nl.r1a.grassmaps.core.services.ScreenSettingsValues
import nl.r1a.grassmaps.core.services.SunTimes
import nl.r1a.grassmaps.core.services.UiLanguage
import nl.r1a.grassmaps.core.services.UnitSettings
import nl.r1a.grassmaps.core.services.WindowEffects
import nl.r1a.grassmaps.core.services.resolveTheme
import nl.r1a.grassmaps.core.services.sunTimesForLocation
import nl.r1a.grassmaps.core.services.uiLocale
import nl.r1a.grassmaps.map.DistanceReadout
import nl.r1a.grassmaps.map.DistanceUnit
import nl.r1a.grassmaps.map.MapDistance
import nl.r1a.grassmaps.map.MapSurface
import nl.r1a.grassmaps.map.MapSurfaceView
import nl.r1a.grassmaps.map.PuckAgeFormatter
import nl.r1a.grassmaps.map.RenderedPlace
import nl.r1a.grassmaps.map.prepareMapEngine
import nl.r1a.grassmaps.map.rememberMapSurface
import nl.r1a.grassmaps.navigation.NavigationCameraController
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.navigation.RouteRelation
import nl.r1a.grassmaps.places.SEARCH_HISTORY_CLEAR_COMMAND
import nl.r1a.grassmaps.places.SEARCH_SCREEN_COMMAND
import nl.r1a.grassmaps.places.SearchScreenSession
import nl.r1a.grassmaps.places.SearchScreenState
import nl.r1a.grassmaps.places.SearchScreenStatus
import nl.r1a.grassmaps.plugin.api.contract.CommandId
import nl.r1a.grassmaps.plugin.api.contract.PluginId
import nl.r1a.grassmaps.plugin.api.contract.PluginManagement
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.error.onFailure
import nl.r1a.grassmaps.plugin.api.host.MapEvent
import nl.r1a.grassmaps.plugin.api.model.BuiltInProfiles
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.CameraUpdate
import nl.r1a.grassmaps.plugin.api.model.DownloadsState
import nl.r1a.grassmaps.plugin.api.model.FavouriteListSummary
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouritePointSummary
import nl.r1a.grassmaps.plugin.api.model.FavouriteSpecial
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.ProfileId
import nl.r1a.grassmaps.plugin.api.model.ProfilesState
import nl.r1a.grassmaps.plugin.api.model.RouteHistoryEntry
import nl.r1a.grassmaps.plugin.api.model.RoutePlanPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanRole
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.model.RoutePlanStatus
import nl.r1a.grassmaps.plugin.api.model.ScreenOffset
import nl.r1a.grassmaps.plugin.api.model.SlottedLayer
import nl.r1a.grassmaps.plugin.api.model.StyleDiff
import nl.r1a.grassmaps.plugin.api.model.StyleId
import nl.r1a.grassmaps.plugin.api.model.StyleSpec
import nl.r1a.grassmaps.plugin.api.model.TrackLibraryState
import nl.r1a.grassmaps.plugin.api.model.TrackSort
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.model.WebMercator
import nl.r1a.grassmaps.plugin.api.provider.MapLayerContract
import nl.r1a.grassmaps.plugin.api.provider.MapLayerProvider
import nl.r1a.grassmaps.plugin.api.provider.PlaceSource
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteOptions
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.NetworkSwitches
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.widget.SpeedWidgetValue
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartAxis
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRange
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartStretch
import nl.r1a.grassmaps.plugin.ui.api.LayerStyleRow
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenState
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenStatus
import nl.r1a.grassmaps.plugin.ui.api.ProfileColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.floatingSurface
import nl.r1a.grassmaps.plugin.ui.api.sheetSurface
import nl.r1a.grassmaps.plugins.downloads.ui.DownloadsScreenContent
import nl.r1a.grassmaps.plugins.downloads.ui.DownloadsUiContract
import nl.r1a.grassmaps.plugins.downloads.ui.OblastNames
import nl.r1a.grassmaps.plugins.favourites.layer.FavouritesLayerController
import nl.r1a.grassmaps.plugins.favourites.layer.MarkerShape
import nl.r1a.grassmaps.plugins.favourites.layer.favouriteShapeChoices
import nl.r1a.grassmaps.plugins.favourites.layer.isGroupShown
import nl.r1a.grassmaps.plugins.favourites.ui.FavouritesUiContract
import nl.r1a.grassmaps.plugins.guidance.ui.GuidanceInput
import nl.r1a.grassmaps.plugins.guidance.ui.GuidancePanelContent
import nl.r1a.grassmaps.plugins.guidance.ui.GuidanceStatus
import nl.r1a.grassmaps.plugins.guidance.ui.guidancePanel
import nl.r1a.grassmaps.plugins.info.widgets.InfoWidgetsContract
import nl.r1a.grassmaps.plugins.layers.panel.LayersButton
import nl.r1a.grassmaps.plugins.layers.panel.MapStyleChoice
import nl.r1a.grassmaps.plugins.layers.panel.swatch
import nl.r1a.grassmaps.plugins.manager.PluginManagerScreen
import nl.r1a.grassmaps.plugins.map.controls.CameraMode
import nl.r1a.grassmaps.plugins.map.controls.ScaleBar
import nl.r1a.grassmaps.plugins.map.controls.ScaleBarReading
import nl.r1a.grassmaps.plugins.map.controls.ScaleBarUnit
import nl.r1a.grassmaps.plugins.profiles.ui.ProfileSwitchBar
import nl.r1a.grassmaps.plugins.profiles.ui.ProfilesUiContract
import nl.r1a.grassmaps.plugins.raster.RasterAreaSectionActions
import nl.r1a.grassmaps.plugins.raster.RasterAreaSectionModel
import nl.r1a.grassmaps.plugins.raster.RasterLayerPanel
import nl.r1a.grassmaps.plugins.raster.RasterPlacement
import nl.r1a.grassmaps.plugins.route.layer.RouteColourMode
import nl.r1a.grassmaps.plugins.route.layer.RouteLineDrawing
import nl.r1a.grassmaps.plugins.route.planner.RoutePlannerContract
import nl.r1a.grassmaps.plugins.route.relations.AssembledRoute
import nl.r1a.grassmaps.plugins.route.relations.RouteRelationTap
import nl.r1a.grassmaps.plugins.route.relations.RouteRelationsGeometry
import nl.r1a.grassmaps.plugins.route.relations.RouteRelationsMapController
import nl.r1a.grassmaps.plugins.route.relations.only
import nl.r1a.grassmaps.plugins.track.library.TrackLibraryContract
import nl.r1a.grassmaps.routing.selectedRoute
import nl.r1a.grassmaps.tracks.ElevationProfile
import nl.r1a.grassmaps.tracks.ElevationProfiler
import nl.r1a.grassmaps.tracks.StoredTrack
import nl.r1a.grassmaps.tracks.TrackId
import nl.r1a.grassmaps.tracks.TrackPalette
import nl.r1a.grassmaps.tracks.TrackSummary
import nl.r1a.grassmaps.tracks.distanceMeters
import nl.r1a.grassmaps.ui.shell.AlertsScreenHost
import nl.r1a.grassmaps.ui.shell.BOTTOM_SHEET_KEY
import nl.r1a.grassmaps.ui.shell.BottomChrome
import nl.r1a.grassmaps.ui.shell.ControlBarLabels
import nl.r1a.grassmaps.ui.shell.ControlButton
import nl.r1a.grassmaps.ui.shell.ControlIcon
import nl.r1a.grassmaps.ui.shell.FavouritesListsHost
import nl.r1a.grassmaps.ui.shell.FittedLabel
import nl.r1a.grassmaps.ui.shell.FollowTrackSheet
import nl.r1a.grassmaps.ui.shell.GrassMapsTheme
import nl.r1a.grassmaps.ui.shell.GridWidget
import nl.r1a.grassmaps.ui.shell.LayerMarkerShapeOptions
import nl.r1a.grassmaps.ui.shell.LayerSection
import nl.r1a.grassmaps.ui.shell.LayerStyleChoices
import nl.r1a.grassmaps.ui.shell.LayerToggle
import nl.r1a.grassmaps.ui.shell.LayersSheet
import nl.r1a.grassmaps.ui.shell.LocalBottomChrome
import nl.r1a.grassmaps.ui.shell.MapControlBar
import nl.r1a.grassmaps.ui.shell.MapControlMetrics
import nl.r1a.grassmaps.ui.shell.MapLayoutSheet
import nl.r1a.grassmaps.ui.shell.MapLayoutTab
import nl.r1a.grassmaps.ui.shell.MapQuickAccessButton
import nl.r1a.grassmaps.ui.shell.MapScaleBar
import nl.r1a.grassmaps.ui.shell.NavigationAlertSwitch
import nl.r1a.grassmaps.ui.shell.NavigationAnnouncement
import nl.r1a.grassmaps.ui.shell.NavigationScreenHost
import nl.r1a.grassmaps.ui.shell.NavigationSheet
import nl.r1a.grassmaps.ui.shell.PlaceCardHost
import nl.r1a.grassmaps.ui.shell.PlacePin
import nl.r1a.grassmaps.ui.shell.RelationAnalysisPanel
import nl.r1a.grassmaps.ui.shell.RoutePlanPanel
import nl.r1a.grassmaps.ui.shell.RoutePlanSheetView
import nl.r1a.grassmaps.ui.shell.RouteSummaryCardContent
import nl.r1a.grassmaps.ui.shell.SavedTileTarget
import nl.r1a.grassmaps.ui.shell.SearchOpenState
import nl.r1a.grassmaps.ui.shell.SearchResultPins
import nl.r1a.grassmaps.ui.shell.SearchScreenHost
import nl.r1a.grassmaps.ui.shell.THUMB_ARC_WIDTH
import nl.r1a.grassmaps.ui.shell.TrackAnalysisPanel
import nl.r1a.grassmaps.ui.shell.TrackImportConfirmSheet
import nl.r1a.grassmaps.ui.shell.TrackImportNoticeBar
import nl.r1a.grassmaps.ui.shell.TrackLibraryHost
import nl.r1a.grassmaps.ui.shell.TrackMapCard
import nl.r1a.grassmaps.ui.shell.TrackMapCardAction
import nl.r1a.grassmaps.ui.shell.TrackMapCardHost
import nl.r1a.grassmaps.ui.shell.TrackTap
import nl.r1a.grassmaps.ui.shell.WidgetsSavedSheetActions
import nl.r1a.grassmaps.ui.shell.ZoomSliderContent
import nl.r1a.grassmaps.ui.shell.aboveBottomSheet
import nl.r1a.grassmaps.ui.shell.followTrackSheetDisplay
import nl.r1a.grassmaps.ui.shell.navigationAnnouncement
import nl.r1a.grassmaps.ui.shell.placeTitle
import nl.r1a.grassmaps.ui.shell.repeatedAnnouncement
import nl.r1a.grassmaps.ui.shell.reportsBottomChrome
import nl.r1a.grassmaps.ui.shell.routePlanBackView
import nl.r1a.grassmaps.ui.shell.routePlanTurns
import nl.r1a.grassmaps.ui.shell.routeSummaryCard
import nl.r1a.grassmaps.ui.shell.routeTurnStep
import nl.r1a.grassmaps.ui.shell.trackImportConfirmContent
import nl.r1a.grassmaps.ui.shell.trackImportNotice
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import nl.r1a.grassmaps.plugin.api.model.Route as MarkedRoute
import nl.r1a.grassmaps.plugins.contours.R as ContourStrings
import nl.r1a.grassmaps.plugins.favourites.layer.R as FavouritesLayerStrings
import nl.r1a.grassmaps.plugins.layers.panel.R as LayersStrings
import nl.r1a.grassmaps.plugins.profiles.ui.R as ProfileIcons
import nl.r1a.grassmaps.plugins.raster.R as RasterStrings
import nl.r1a.grassmaps.plugins.route.relations.R as RouteRelationStrings
import nl.r1a.grassmaps.ui.shell.R as ShellStrings

private val MEADOW_STYLE_PLUGIN = PluginId("style.meadow")
private val TRAIL_STYLE_PLUGIN = PluginId("style.trail")
internal val MEADOW = StyleId("meadow")
internal val MEADOW_DARK = StyleId("meadow-dark")
internal val TRAIL = StyleId("trail")
internal val TRAIL_DARK = StyleId("trail-dark")
private const val TAG = "GrassMapsMap"
internal const val BAR_PADDING_DP = 16

/** From this font scale the credit reaches the scale bar, so the bar stands above the credit. */
private const val SCALE_BAR_ABOVE_CREDIT_FONT_SCALE = 1.3f

// T-0612: Search is the first child of the one bottom bar. It keeps its own
// 48 dp tap target so opening search is as easy as pressing any other control.
private const val SEARCH_COLLAPSED_MIN_HEIGHT_DP = 48

/** The canon bottom bar: 58 dp high, with 42 dp profile faces in 48 dp targets. */
internal const val MAP_BOTTOM_BAR_HEIGHT_DP = 58
private const val MAP_CREDIT_CLEARANCE_DP = 12

/** How often a by-sun theme recomputes the day boundary (T-0111). */
private const val SUN_REFRESH_MILLIS = 30_000L

/** Long enough to read the notice and reach its button; chosen, not measured. */
private const val LOCATION_OFF_NOTICE_MILLIS = 10_000L

/** The platform's default animator scale, used where getDurationScale is unavailable. */
private const val DEFAULT_ANIMATOR_SCALE = 1f

/**
 * `ValueAnimator.setDurationScale` is the platform's hidden counterpart of
 * `getDurationScale`. A scale of zero makes camera moves jump (T-0111). The
 * call is reflected so the app needs no system permission; a platform that
 * hides it leaves the current scale in place.
 */
@SuppressLint("PrivateApi")
private fun setAnimatorDurationScale(scale: Float) {
    try {
        val setter =
            ValueAnimator::class.java.getDeclaredMethod("setDurationScale", java.lang.Float.TYPE)
        setter.isAccessible = true
        setter.invoke(null, scale)
    } catch (error: ReflectiveOperationException) {
        Log.w(TAG, "animator duration scale not set: ${error.javaClass.simpleName}")
    }
}

/** The map switcher's own bottom-chrome key, so transient banners can clear it. */
private val PROFILE_SWITCH_KEY: Any = Any()

// The bar inside the chevron's sheet reports apart from the map's own bar, so
// closing the sheet never forgets the map bar's reach.
private val SHEET_BAR_KEY: Any = Any()

/**
 * The bar sits 4 dp lower than the other bottom-start controls. A spacer above
 * it reports 16 dp more chrome, so the map credit stays above the bar without
 * moving any other control.
 */
internal const val PROFILE_SWITCH_DROP_DP = 4
internal const val PROFILE_SWITCH_CREDIT_GAP_DP = 16

/**
 * The chevron at the right end of the bottom bar opens the widgets and Saved
 * sheet. It is permanent, so it is a named constant rather than a bar slot.
 */
internal const val SHEET_CHEVRON_TARGET_DP = 48
private const val SHEET_CHEVRON_GLYPH_DP = 24
private const val BAR_INSET_DP = 6
private const val BAR_SLOT_GAP_DP = 8
private const val BAR_SEARCH_GAP_DP = 8
private const val BAR_SEARCH_WIDTH_DP = 104

/** The narrowest slot a short label still reads in; below it only the icon stays. */
private const val BAR_SEARCH_LABEL_MIN_WIDTH_DP = 84

/** The narrowest screen on which the bar's full search slot leaves room for every other control. */
private const val BAR_FULL_SCREEN_WIDTH_DP = 406
private const val BAR_SEARCH_FONT_SP = 16
private const val DIVIDER_WIDTH_DP = 1
private const val DIVIDER_HEIGHT_DP = 28

internal const val ARC_BOTTOM_CLEARANCE_DP = 120
internal const val WIDGET_GRID_GAP_DP = 8

/** The smallest gap the credit line keeps to the route card above it and to the sheet below it. */
internal const val CREDIT_MIN_GAP_DP = 4

/** The open credit keeps this height on the lowest screen: the closing line and two lines of the card at font 2.0. */
internal const val CREDIT_MIN_OPEN_HEIGHT_DP = 96

/** Gap between the permanent bar and the Layers button. */
private const val LAYERS_GAP_DP = 8

/** The height of LayersButton (`LAYERS_BUTTON_DP`), used to stack the scale bar above it. */
private const val LAYERS_BUTTON_HEIGHT_DP = 48

/**
 * Extra gap so the lifted credit clears the centred Layers target and the
 * overlay padding under it. Round 12 P3-1 measured the drawn gap at about
 * 1 dp at font 1.0; this gap keeps the lift at least 8 dp clear of the
 * button edge as drawn.
 */
private const val CREDIT_LAYERS_GAP_DP = 16

/** The credit rises by the centred Layers target, one gap and the overlay padding. */
internal const val ARC_CREDIT_LIFT_DP = LAYERS_BUTTON_HEIGHT_DP + LAYERS_GAP_DP + CREDIT_LAYERS_GAP_DP

/**
 * The bottom-start mark's lift. The engine draws no logo anymore, so the
 * credit is the only mark: one decision, no stack to separate.
 */
internal data class BottomMarkInsets(
    val credit: Dp,
)

internal fun bottomMarkInsets(
    arc: Boolean,
    navigationActive: Boolean,
    bottomSheetShown: Boolean,
): BottomMarkInsets {
    val arcLift = arc && !navigationActive && !bottomSheetShown
    return BottomMarkInsets(credit = if (arcLift) ARC_CREDIT_LIFT_DP.dp else 0.dp)
}

/**
 * Bottom insets, in dp, for Layers, the scale bar and the notice stack. All are
 * measured inside navigationBarsPadding, so they compare directly with the
 * bar's own reach. [noticesDp] is 0 when Layers sits at the end, clear of the
 * centred notices.
 */
internal data class MapBottomInsets(
    val layersDp: Int,
    val scaleBarDp: Int,
    val noticesDp: Int,
)

/**
 * The rail clears the permanent bottom bar: a 48 dp chevron plus its 16 dp
 * credit spacer, less the 4 dp drop, and an [LAYERS_GAP_DP] gap. Layers is the
 * rail's top button, and the scale bar stands beside the rail. With the
 * one-thumb arc, Layers centres above the bar instead, and the scale bar takes
 * the end under the arc.
 */
internal fun mapBottomInsets(arc: Boolean): MapBottomInsets {
    val barReach = SHEET_CHEVRON_TARGET_DP + PROFILE_SWITCH_CREDIT_GAP_DP - PROFILE_SWITCH_DROP_DP
    val layers = BAR_PADDING_DP + barReach + LAYERS_GAP_DP
    val barTop = BAR_PADDING_DP - PROFILE_SWITCH_DROP_DP + MAP_BOTTOM_BAR_HEIGHT_DP
    val scaleBar = if (arc) barTop + LAYERS_GAP_DP else layers
    val notices = if (arc) layers + LAYERS_BUTTON_HEIGHT_DP + BANNER_STACK_GAP_DP else 0
    return MapBottomInsets(layersDp = layers, scaleBarDp = scaleBar, noticesDp = notices)
}

/** The read-only route card sits just below the status bar, over the map. */
internal const val ROUTE_CARD_TOP_DP = 8

/**
 * The room the end-side control bar takes, with its screen padding and one gap.
 * A tall widget grid or the scale bar stops before it (T-0612).
 */
internal fun controlBarEndInset(controlBarWidth: Dp): Dp = controlBarWidth + (BAR_PADDING_DP + WIDGET_GRID_GAP_DP).dp

/**
 * Whether the planner sheet is composed for the plan's state (T-0612). A ready
 * route is round 8 `x-route-preview`: the sheet holds the preview and every
 * press, and the read-only card at the top holds the route's ends. The picking,
 * planning and failed states keep the sheet for their hints and recovery.
 */
internal fun routePlanSheetShown(status: RoutePlanStatus): Boolean = status != RoutePlanStatus.Idle

/**
 * The open map layout sheet on [tab]. [fromHalfSheet] marks a sheet the
 * chevron's sheet opened through Edit or Add, so Back returns there.
 */
internal data class LayoutSheetOpen(
    val tab: MapLayoutTab,
    val fromHalfSheet: Boolean = false,
)

/**
 * Whether the read-only route card is composed for [plan] (T-0612). It names the
 * destination from the moment one is set, so picking a start, planning and a
 * failure never leave the user without the place the route goes to.
 */
internal fun routeSummaryCardShown(plan: RoutePlanState): Boolean = routePlanSheetShown(plan.status) && plan.destination != null

/**
 * Whether any bottom sheet lies over the map. The flags cover the sheets whose
 * open state this screen owns, from their first frame. [sheetReachPx] covers
 * every other sheet that reports under `BOTTOM_SHEET_KEY`, as the place card.
 */
internal fun mapSheetOpen(
    widgetsSheetOpen: Boolean,
    layersSheetShown: Boolean,
    bottomSheetShown: Boolean,
    sheetReachPx: Int,
): Boolean = widgetsSheetOpen || layersSheetShown || bottomSheetShown || sheetReachPx > 0

/**
 * Whether the map control rail and the quick-access button are composed. Round 8
 * `x-route-preview` draws none over a ready route, and round 9 `k-half` and
 * `k-layers` none while a sheet is open: the rail rides above the bottom sheet,
 * and a tall sheet pushed it into the top card and the status bar. The open credit
 * card hides them too: at a large font it reaches under the rail's lowest button.
 */
internal fun mapControlsShown(
    navigationActive: Boolean,
    status: RoutePlanStatus,
    sheetOpen: Boolean,
    creditCardOpen: Boolean,
): Boolean = !navigationActive && status != RoutePlanStatus.Ready && !sheetOpen && !creditCardOpen

/**
 * The widget grid's top inset under the status bar. A shown route card sits at
 * the top too, so the grid moves below its measured height and the card never
 * hides a widget at any font scale (round 9 review).
 */
internal fun widgetGridTopInset(routeCardHeight: Dp?): Dp {
    val base = (BAR_PADDING_DP + WIDGET_GRID_GAP_DP + MAP_BOTTOM_BAR_HEIGHT_DP).dp
    val card = routeCardHeight ?: return base
    return maxOf(base, ROUTE_CARD_TOP_DP.dp + card + WIDGET_GRID_GAP_DP.dp)
}

/**
 * Whether the widgets give their place to the map credit: between the widgets
 * and [creditFloor], an open sheet's top edge or the credit's own place without
 * one, there is no room for the credit, [creditMark] tall with its card when
 * that is open. The credit is required, the widgets are not, even while they are
 * edited: they return when the sheet or the card closes.
 */
internal fun widgetsYieldToCredit(
    widgetsBottom: Dp,
    creditMark: Dp,
    creditFloor: Dp,
): Boolean =
    creditMark > 0.dp &&
        widgetsBottom + (WIDGET_GRID_GAP_DP + CREDIT_MIN_GAP_DP).dp + creditMark > creditFloor

/** The height a sheet leaves free at the top: what ends at [topEdge] and the credit, [creditHeight] tall, under it. */
internal fun sheetTopReserve(
    topEdge: Dp,
    creditHeight: Dp,
): Dp = topEdge + creditHeight + (CREDIT_MIN_GAP_DP * 2).dp

/**
 * The tallest the map credit may be with its card open, between [topEdge] and
 * [floor]. [shared] says the route planner sheet or the navigation cards need
 * part of that room, so the card takes half of it and scrolls.
 */
internal fun creditMaxOpenHeight(
    topEdge: Dp,
    floor: Dp,
    shared: Boolean,
): Dp {
    val room = floor - topEdge - (CREDIT_MIN_GAP_DP * 2).dp
    return maxOf(if (shared) room / 2 else room, CREDIT_MIN_OPEN_HEIGHT_DP.dp)
}

/** Measures this content but leaves it out of the drawing, of touch and of the screen reader unless [shown]. */
private fun Modifier.placedWhen(shown: Boolean): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (shown) {
                placeable.place(0, 0)
            }
        }
    }

private const val BANNER_CORNER_DP = 8
private const val BANNER_HORIZONTAL_DP = 16
private const val BANNER_VERTICAL_DP = 10
private const val BANNER_FONT_SP = 14
private const val DISTANCE_BADGE_MILLIS = 4_000L
private const val TRACK_IMPORT_NOTICE_MILLIS = 8_000L
private const val BANNER_STACK_GAP_DP = 8
private const val NO_GROUPS_FONT_SP = 13

/** Before the bar exists, the loading notice sits where the banner stack will, above the bar. */
private const val LOAD_NOTICE_BOTTOM_DP = BAR_PADDING_DP + MAP_BOTTOM_BAR_HEIGHT_DP + BANNER_STACK_GAP_DP
private const val BANNER_TICK_MILLIS = 1_000L

private const val METRE_DECIMALS = 1
private const val KILOMETRE_DECIMALS = 2
private const val WHOLE_VALUE_MIN = 1.0

/**
 * The ground metres one dp covers at [zoom] and [point]'s latitude. The map's
 * camera zoom is already in density-independent units, so this needs no screen
 * density.
 */
private fun metresPerDp(
    point: GeoPoint,
    zoom: Double,
): Double = WebMercator.EQUATOR_METERS_PER_PIXEL * cos(Math.toRadians(point.latitude)) / 2.0.pow(zoom)

/** One style variant and its layers, loaded once for the screen's lifetime. */
internal data class MapStyle(
    val spec: StyleSpec,
    val layers: List<SlottedLayer>,
)

internal data class MapBundle(
    val styles: Map<StyleId, MapStyle>,
    val sources: MapSources,
    /** Where the map opens: the view the user left, else the installed maps. */
    val camera: Camera,
)

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun MapScreen(
    container: AppContainer,
    harness: MapHarness,
    activity: Activity,
) {
    // The shell and the map take their dark flag from one decision (T-0111).
    // A capture fixture or the debug pin still wins over every stored choice.
    val fixture by container.navigationScreenFixture.state.collectAsState()
    val themeOverride by container.darkTheme.collectAsState()
    val screenSettings by
        produceState(initialValue = ScreenSettingsValues()) {
            withContext(Dispatchers.IO) { container.screenSettings.active.collect { value = it } }
        }
    val systemDark = isSystemInDarkTheme()
    val fixPoint = remember { mutableStateOf<GeoPoint?>(null) }
    var sunTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(container) { container.locationFixes.collect { fix -> fixPoint.value = fix?.position } }
    LaunchedEffect(screenSettings.nightMap) {
        while (screenSettings.nightMap == NightMapMode.BY_SUN) {
            delay(SUN_REFRESH_MILLIS)
            sunTick++
        }
    }
    val sunTimes =
        remember(fixPoint.value, sunTick, screenSettings.nightMap) {
            if (screenSettings.nightMap == NightMapMode.BY_SUN && fixPoint.value != null) {
                sunTimesForLocation(Clock.systemUTC(), fixPoint.value!!.latitude, fixPoint.value!!.longitude)
            } else {
                null
            }
        }
    val decision =
        resolveTheme(
            values = screenSettings,
            systemDark = systemDark,
            pin = fixture?.dark ?: themeOverride,
            sunTimes = sunTimes,
            clock = Clock.systemUTC(),
        )
    // The in-app language changes only the composition's context and the
    // key-based strings. No configuration is sent to the activity, so the map
    // surface survives the change (T-0111).
    val baseContext = LocalContext.current
    val currentConfiguration = LocalConfiguration.current
    // Numbers, day names and the routing engine's turn texts read the process
    // default, so it follows the app language. The phone's own locale comes from
    // the configuration, which the default no longer tells.
    val locale =
        remember(screenSettings.language, currentConfiguration) {
            uiLocale(screenSettings.language, currentConfiguration.locales[0]).also(Locale::setDefault)
        }
    val localizedContext =
        remember(baseContext, currentConfiguration, locale) {
            val configuration = Configuration(currentConfiguration)
            configuration.setLocale(locale)
            LocalizedContext(baseContext, baseContext.createConfigurationContext(configuration).resources)
        }
    val mutableStrings = remember(baseContext) { (baseContext.applicationContext as GrassMapsApplication).mutableStrings }
    // Swap before the content composes, so key-based strings use the new locale
    // in the same frame as the composable ones. No activity configuration changes.
    // The content takes this instance, not the container's stable reference: a
    // `remember` keyed on the reference would keep the old language.
    val strings =
        remember(localizedContext, mutableStrings) {
            AndroidStrings(localizedContext, localizedContext.resources).also(mutableStrings::use)
        }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
    ) {
        GrassMapsTheme(dark = decision.shellDark) {
            MapScreenContent(
                container = container,
                strings = strings,
                harness = harness,
                activity = activity,
                mapDark = decision.mapDark,
                systemDark = systemDark,
                screenSettings = screenSettings,
                sunTimes = sunTimes,
            )
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapScreenContent(
    container: AppContainer,
    strings: Strings,
    harness: MapHarness,
    activity: Activity,
    mapDark: Boolean,
    systemDark: Boolean,
    screenSettings: ScreenSettingsValues,
    sunTimes: SunTimes?,
) {
    val context = LocalContext.current
    // The keep-awake flag and the animator scale belong to this screen, not to
    // the settings store: a leak would leave the window lit or animations off
    // after the map is gone (T-0111).
    val screenEffects =
        remember(activity) {
            ScreenEffectsController(
                object : WindowEffects {
                    override fun setKeepScreenOn(enabled: Boolean) {
                        val flags = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        if (enabled) activity.window.addFlags(flags) else activity.window.clearFlags(flags)
                    }

                    override fun durationScale(): Float =
                        if (Build.VERSION.SDK_INT >=
                            Build.VERSION_CODES.TIRAMISU
                        ) {
                            ValueAnimator.getDurationScale()
                        } else {
                            DEFAULT_ANIMATOR_SCALE
                        }

                    override fun setDurationScale(scale: Float) {
                        setAnimatorDurationScale(scale)
                    }
                },
            )
        }
    DisposableEffect(screenEffects) { onDispose { screenEffects.restore() } }
    LaunchedEffect(screenEffects, screenSettings.keepScreenOn, screenSettings.animationsEnabled) {
        screenEffects.apply(screenSettings.keepScreenOn, screenSettings.animationsEnabled)
    }
    var bundle by remember { mutableStateOf<MapBundle?>(null) }
    LaunchedEffect(container) {
        bundle =
            withContext(Dispatchers.IO) {
                prepareMapEngine(context.applicationContext, container.rasterTiles.policy)
                loadBundle(container, context.applicationContext)
            }
        if (bundle == null) {
            Log.w(TAG, "no map style provider; check the style.meadow plugin manifest")
        }
    }
    val loaded = bundle
    if (loaded == null) {
        Box(Modifier.fillMaxSize().background(LocalShellColors.current.map)) {
            GlassNotice(
                text = stringResource(MapLoadNotice.Loading.text),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = LOAD_NOTICE_BOTTOM_DP.dp),
            )
        }
        return
    }
    // A region installed or removed while this screen is open must draw
    // without a restart. The region store publishes the packs it mounted, so
    // that list, and not a fix or a recomposition, decides when the sources are
    // resolved again.
    var sources by remember(loaded) { mutableStateOf(loaded.sources) }
    LaunchedEffect(container, loaded) {
        val store = container.regionStore ?: return@LaunchedEffect
        mapSourcesFollowing(loaded.sources, store.data.map { it.installed }) {
            withContext(Dispatchers.IO) { MapSources.resolve(context.applicationContext, container.regionsRoot) }
        }.collect { next ->
            sources = next
            Log.i(TAG, "map sources reloaded region=${next.regionName} contours=${next.hasContours}")
        }
    }
    val ageLabel =
        remember(context) {
            PuckAgeFormatter { ageMillis -> formatPuckAge(context, ageMillis) }
        }
    val initialStyle = loaded.styles.getValue(MEADOW).spec
    // Only the base style owns the surface. A language change recomposes the
    // screen but keeps this key, so the map is never rebuilt (T-0111).
    val surface =
        key(mapSurfaceIdentity(initialStyle.id, screenSettings.language)) {
            rememberMapSurface(
                initialStyle = initialStyle,
                // A surface rebuilt in this run, after a change of language, keeps the view.
                initialCamera = container.mapSession.cameraOrNull() ?: loaded.camera,
                sourceResolver = { loaded.sources.uri(it) },
                ageLabel = ageLabel,
                dark = mapDark,
                appTiles = loaded.sources.tileSources,
                labels = container.mapLabelSettings.options,
            )
        }
    val drawn = remember(surface.host) { mutableStateOf(loaded.sources) }
    LaunchedEffect(surface.host, sources) {
        // The surface was built with the first resolution; only a later one is
        // a change, and an unchanged one would rebuild the plan for nothing.
        if (sources === loaded.sources) {
            return@LaunchedEffect
        }
        surface.host.setSources(sources::uri, sources.tileSources).onFailure { error ->
            Log.w(TAG, "map sources rejected: $error")
        }
        val previous = drawn.value
        drawn.value = sources
        if (container.locationController.mode.value == CameraMode.Free) {
            val center = container.mapSession.cameraOrNull()?.center
            val position =
                container.cameraModes.position.value
                    ?.position
            moveToNewOblast(previous, sources, center, position)?.let { move ->
                surface.host.moveCamera(move).onFailure { error -> Log.w(TAG, "new map not shown: $error") }
            }
        }
    }
    val shown = remember(loaded, sources) { loaded.copy(sources = sources) }
    BindMapSession(container, container.mapSession, surface)
    CompositionLocalProvider(LocalBottomChrome provides remember { BottomChrome() }) {
        MapContent(container, strings, surface, shown, harness, activity, mapDark, systemDark, screenSettings, sunTimes)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun BindMapSession(
    container: AppContainer,
    session: MapSessionHolder,
    surface: MapSurface,
) {
    DisposableEffect(session, surface.host) {
        session.bind(surface.host)
        onDispose { session.unbind(surface.host) }
    }
    LaunchedEffect(session, surface.host) {
        surface.host.camera.collect { camera -> session.recordCamera(camera) }
    }
}

/**
 * The map screen's content: the map plus the overlays that read long-lived
 * state. A per-frame or per-fix value is never collected here. The camera is
 * read at the event that needs it, the navigation state is read by
 * [NavigationOverlay], and the search markers are read by [SearchOverlay], so
 * a pan or a fix re-runs one leaf and not this body.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapContent(
    container: AppContainer,
    strings: Strings,
    surface: MapSurface,
    bundle: MapBundle,
    harness: MapHarness,
    activity: Activity,
    mapDark: Boolean,
    systemDark: Boolean,
    screenSettings: ScreenSettingsValues,
    sunTimes: SunTimes?,
) {
    val context = LocalContext.current
    val devToolsVisible by container.devToolsVisible.collectAsState()
    val windowColors = LocalShellColors.current
    // A refused foreground start is one event, not a state: the session has
    // already ended by the time this screen sees it.
    var permissionNotice by remember { mutableStateOf(false) }
    LaunchedEffect(container.navigationStartNotices) {
        container.navigationStartNotices.notices.collect { permissionNotice = true }
    }
    var locationOffNotice by remember { mutableStateOf<LocationOffNotice?>(null) }
    // Each request is a new object, so a second tap shows the notice for its full time again.
    LaunchedEffect(locationOffNotice) {
        if (locationOffNotice != null) {
            delay(LOCATION_OFF_NOTICE_MILLIS)
            locationOffNotice = null
        }
    }
    val scope = rememberCoroutineScope()
    val cameraMode by container.locationController.mode.collectAsState()
    val headingKnown by container.cameraModes.headingKnown.collectAsState(false)
    val density = LocalDensity.current
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val markerOffset = container.positionOffset
    val screenOffset =
        remember(markerOffset, viewport, density) {
            markerOffset.resolve(
                viewportWidthDp = with(density) { viewport.width.toDp().value },
                viewportHeightDp = with(density) { viewport.height.toDp().value },
            )
        }
    LaunchedEffect(surface.host, screenOffset) {
        if (screenOffset.x == 0f && screenOffset.y == 0f) {
            return@LaunchedEffect
        }
        surface.host.setPositionOffset(screenOffset).onFailure { error ->
            Log.w(TAG, "position offset rejected: $error")
        }
    }
    LaunchedEffect(container.tracks) {
        container.tracks.reload().onFailure { error ->
            Log.w(TAG, "track library not loaded: $error")
        }
    }
    LaunchedEffect(surface.host, container.regionOutlinesLayer) {
        container.regionOutlinesLayer.run()
    }
    LaunchedEffect(surface.host, container.trackLayer) {
        container.trackLayer.run()
    }
    LaunchedEffect(surface.host, container.favouritesLayer) {
        container.favouritesLayer.run()
    }
    LaunchedEffect(cameraMode, container) {
        if (cameraMode != CameraMode.Heading) {
            return@LaunchedEffect
        }
        // Collecting is what starts the cold compass flow; heading mode is its
        // only consumer, so free and follow keep the rotation-vector sensor off.
        container.heading.collect { }
    }
    LaunchedEffect(container.locationController, surface.host) {
        container.locationController.syncToHost()

        // A link parked before this surface bound is replayed when the
        // collection starts, after the follow recentre, so it wins the first
        // frame. A link delivered while the surface stays bound arrives on the
        // same flow, which is what moves the camera in a running instance
        // without a recomposition (T-0211). A move the host refuses is visible:
        // the link would otherwise leave the map unmoved.
        container.links.pendingMoves.collect {
            val linkOutcome = container.links.applyPending(surface.host)
            if (linkOutcome is Outcome.Failure) {
                Toast.makeText(context, R.string.link_not_opened, Toast.LENGTH_LONG).show()
            } else {
                container.links.takeLinkedPlace()?.let { place -> PlaceCardSession.show(pointCard(place.point, place.label)) }
            }
        }
    }
    // Both events repeat, so a collector that starts after the first frame
    // still sees the next one. A full frame or an idle engine means every
    // tile the style asked for is ready.
    var mapDrawn by remember(surface.host) { mutableStateOf(false) }
    LaunchedEffect(surface.host) {
        surface.host.events.first { event -> (event is MapEvent.FrameRendered && event.full) || event is MapEvent.Idle }
        mapDrawn = true
    }
    // The engine paints white until its style draws, a flash on a dark theme.
    var styleDrawn by remember(surface.host) { mutableStateOf(false) }
    LaunchedEffect(surface.host) {
        var styleLoaded = false
        surface.host.events.first { event ->
            styleLoaded = styleLoaded || event is MapEvent.StyleLoaded
            event is MapEvent.StyleFailed || (styleLoaded && event is MapEvent.FrameRendered)
        }
        styleDrawn = true
    }
    LaunchedEffect(surface.host, devToolsVisible) {
        if (!devToolsVisible) {
            return@LaunchedEffect
        }
        surface.host.events.collect { event ->
            if (event is MapEvent.FrameRendered) {
                container.devTools.onFrame()
            }
        }
    }
    val activeProfile by container.activeProfile.active.collectAsState()
    val profile = activeProfile.profileId
    val profilesPage by ProfilesScreenSession.page.collectAsState()
    val layoutController = remember(container, profile) { container.buttonLayoutController(profile) }
    LaunchedEffect(layoutController) { layoutController.load() }
    val layoutState by layoutController.state.collectAsState()
    val layout = layoutState.layout
    var isEditing by remember { mutableStateOf(false) }
    var layoutSheet by remember { mutableStateOf<LayoutSheetOpen?>(null) }
    // The widget controller is the same instance the grid draws, so an edit
    // from the sheet and one from the grid see the same layout.
    val widgetController = remember(container, profile) { container.widgetLayoutController(profile) }
    val widgetState by widgetController.state.collectAsState()
    var controlBarWidthPx by remember { mutableIntStateOf(0) }
    // The bar's buttons and labels are built from the layout, the mode and the
    // strings, so a camera frame, a fix or a banner does not rebuild them.
    val controlBarButtons =
        remember(layout, context, cameraMode, headingKnown) {
            // The slider replaces the placed zoom pair. The commands stay in the
            // layout catalog and the quick-access choices; only their drawn
            // buttons give way to the pill.
            layoutControlButtons(layout.slots, context, cameraMode, headingKnown).map { button ->
                if (button?.id == MapControlCommands.ZOOM_IN || button?.id == MapControlCommands.ZOOM_OUT) null else button
            }
        }
    val controlBarTexts = remember(context) { controlBarLabels(context) }
    val layoutSheetLabels = remember(strings) { layoutSheetLabels(strings) }
    var distance by remember { mutableStateOf<DistanceReadout?>(null) }
    val shownCard by PlaceCardSession.card.collectAsState()
    // A place without a name is saved and routed to under its category. A bare point is titled as one, and saved under its coordinates.
    val placeCard =
        remember(shownCard, strings) {
            shownCard?.run { copy(name = if (saved) name else placeTitle(name, kind, strings) ?: strings.resolve(POINT_TITLE_KEY)) }
        }
    val listsVisible by FavouritesListsSession.visible.collectAsState()
    val downloadsVisible by DownloadsScreenSession.visible.collectAsState()
    val libraryVisible by TrackLibraryScreen.visible.collectAsState()
    val libraryQuerySequence = remember { longArrayOf(0L) }
    val searchResults by container.searchScreen.state.collectAsState()
    val searchSequence = remember { longArrayOf(0L) }
    var searchExpanded by remember { mutableStateOf(false) }
    // A new value empties the search field, which keeps its own text.
    var searchClears by remember { mutableIntStateOf(0) }
    var openNow by remember(searchClears) { mutableStateOf(false) }
    val openStates by produceState(emptyMap<String, SearchOpenState>(), searchResults.hits, strings) {
        value = container.searchOpenStates(searchResults.hits, strings)
    }
    // The list and the pins read one result set, so the filter applies before both.
    val searchState =
        if (openNow) {
            searchResults.copy(hits = searchResults.hits.filter { openStates[it.id]?.isOpen == true })
        } else {
            searchResults
        }
    var recentSearches by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            recentSearches =
                when (val listed = withContext(Dispatchers.IO) { container.searchHistory.list() }) {
                    is Outcome.Success -> {
                        listed.value.map { it.query }
                    }

                    is Outcome.Failure -> {
                        Log.w(TAG, "search history not read: ${listed.error}")
                        emptyList()
                    }
                }
        }
    }
    var widgetsSavedSheetOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { MapChromeSession.search.collect { searchExpanded = it } }
    val positionAllowed by
        produceState(false) {
            val allowed = withContext(Dispatchers.IO) { container.onlineSearchSettings.positionAllowed }
            allowed.collect { value = it }
        }
    // The camera is rewritten on every move event. This screen reads it at the
    // moment an event needs it, so a pan does not recompose the map content;
    // only the search markers, which have to follow the map, collect it.
    val cameraNow: () -> Camera = remember(surface) { { surface.host.camera.value } }
    // The slider keeps the last zoom it set. Reading the camera once here avoids
    // recomposing the whole screen on every camera frame during a pan or pinch.
    var sliderZoom by remember {
        val start = cameraNow().zoom
        mutableFloatStateOf(if (start.isFinite()) start.toFloat().coerceIn(zoomSliderSpec.min, zoomSliderSpec.max) else zoomSliderSpec.min)
    }
    val slideDescription = stringResource(R.string.control_zoom_slider_description)
    val zoomInDescription = stringResource(R.string.control_zoom_in_description)
    val zoomOutDescription = stringResource(R.string.control_zoom_out_description)
    val zoomSlider =
        remember(sliderZoom, slideDescription, zoomInDescription, zoomOutDescription) {
            ZoomSliderContent(
                spec = zoomSliderSpec,
                value = sliderZoom,
                slideDescription = slideDescription,
                zoomInDescription = zoomInDescription,
                zoomOutDescription = zoomOutDescription,
            )
        }
    // The pill reports an absolute zoom or a step; the camera still moves
    // through the existing zoom commands, one named step at a time. Reading the
    // camera at each gesture keeps the ends correct after a pinch or a replay.
    val dispatchZoom: (Float) -> Unit = { target ->
        val cameraZoom = cameraNow().zoom
        val current = if (cameraZoom.isFinite()) cameraZoom.toFloat().coerceIn(zoomSliderSpec.min, zoomSliderSpec.max) else sliderZoom
        val snapped = zoomSliderSpec.valueAt(zoomSliderSpec.indexOf(target))
        sliderZoom = snapped
        val steps = ((snapped - current) / ZOOM_STEP).roundToInt()
        if (steps != 0) {
            val id = if (steps > 0) MapControlCommands.ZOOM_IN else MapControlCommands.ZOOM_OUT
            scope.launch {
                repeat(abs(steps)) {
                    container.commandBus.invoke(id, JsonObject(emptyMap())).onFailure { error ->
                        Log.w(TAG, "zoom command $id failed: $error")
                    }
                }
            }
        }
    }
    val stepZoom: (Int) -> Unit = { delta ->
        val cameraZoom = cameraNow().zoom
        val current = if (cameraZoom.isFinite()) cameraZoom.toFloat().coerceIn(zoomSliderSpec.min, zoomSliderSpec.max) else sliderZoom
        dispatchZoom(zoomSliderSpec.valueAt(zoomSliderSpec.indexOf(current) + delta))
    }
    // The last fix is the walking origin; without one the camera centre stands in (T-0612).
    val lastFix by container.locationFixes.collectAsState(initial = null)
    val contoursSwitch by container.contoursSettings.enabled.collectAsState()
    val pluginStatuses by container.pluginHost.statuses.collectAsState()
    val contoursPluginOn = pluginStatuses.firstOrNull { it.pluginId == CONTOURS_PLUGIN }?.enabled != false
    val contoursEnabled = contoursSwitch && contoursPluginOn
    val hikingRoutesOn by container.hikingRoutes.enabled.collectAsState()
    val cyclingRoutesOn by container.cyclingRoutes.enabled.collectAsState()
    val favouritesLayerSettings by container.favouritesLayerSettings.active.collectAsState()
    val favouritesLayerPluginOn = pluginStatuses.firstOrNull { it.pluginId == FavouritesLayerController.OWNER }?.enabled != false
    val favouritesLibrary by container.favouritesLayerLibrary.collectAsState()
    val favouriteGroups = remember(favouritesLibrary) { favouritesLibrary.markers.mapNotNull { marker -> marker.group }.distinct() }
    // The lists plugin publishes after a group edit too. Collect it on IO:
    // subscribing activates the plugin, and the layer only needs a signal.
    LaunchedEffect(container) {
        withContext(Dispatchers.IO) {
            var previous: Pair<List<FavouriteListSummary>, List<FavouritePointSummary>>? = null
            container.streamAccess.subscribe<FavouriteListsState>(FavouritesUiContract.listsStream).collect { state ->
                val library = state.lists to state.points
                if (library != previous) {
                    previous = library
                    container.onFavouritesChanged()
                }
            }
        }
    }
    val managerVisible by PluginManagerScreenSession.visible.collectAsState()
    val backupVisible by BackupScreenSession.visible.collectAsState()
    val settingsVisible by ScreenSettingsSession.visible.collectAsState()
    val settingsIndexVisible by SettingsIndexSession.visible.collectAsState()
    val sheetOpenLabel = stringResource(R.string.map_bottom_bar_open_sheet)
    val settingsIndexPage = remember(strings) { settingsIndexContent(strings) }
    val styleChoice by container.mapStyleSettings.active.collectAsState()
    val dark = LocalShellColors.current.dark
    val active = bundle.styles.getValue(mapStyleId(styleChoice, mapDark))
    val activeStyle = active.spec
    val activeLayers = active.layers
    val switchStates by container.privacyStates.collectAsState(initial = container.privacySwitchStates())
    val onlineSearchEnabled = switchStates.firstOrNull { it.switch == NetworkSwitches.onlineSearch }?.enabled == true
    val onlineTilesEnabled = switchStates.firstOrNull { it.switch == NetworkSwitches.onlineTiles }?.enabled == true
    val rasterLayer by container.rasterSettings.active.collectAsState()
    val rasterAreaState by container.rasterAreas.state.collectAsState()
    val rasterAreaPacks by container.rasterAreas.areas.collectAsState()
    LaunchedEffect(container) { container.rasterAreas.prepare() }
    // The layers cards are closed until the user opens them: a permanently open
    // card covers the map's centre on a phone, and the T-0109 layers sheet is
    // where they belong. This is view state, not a setting; the switches inside
    // the cards are the persisted state.
    var layersOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { MapChromeSession.layers.collect { layersOpen = it } }
    val planFlow =
        remember(container) {
            container.streamAccess.subscribe<RoutePlanState>(RoutePlannerContract.stateStream)
        }
    val plan by planFlow.collectAsState(initial = RoutePlanState())
    // T-0612: the planner sheet opens on the route preview. Its pinned bar moves
    // it to Stops, Details or Preferences and back; the sheet composes the
    // editable header only while Stops is in use. A cleared plan closes them.
    var routeSheetView by remember { mutableStateOf(RoutePlanSheetView.Summary) }
    val planFromPosition by PlanFromPosition.start.collectAsState()
    val shownPlan =
        remember(plan, planFromPosition, strings) {
            plan.namingMyPosition(planFromPosition, strings.resolve(MY_POSITION_KEY))
        }
    var plannerWarningsVisible by remember { mutableStateOf(false) }
    var routeCardHeightPx by remember { mutableStateOf<Int?>(null) }
    var widgetsBottomPx by remember { mutableIntStateOf(0) }
    // A reroute keeps the Stops sheet open: adding a via or undoing an edit
    // passes through Planning, and closing the editor there would break the
    // edit. A cleared plan closes it (T-0612).
    LaunchedEffect(plan.status) {
        if (plan.status == RoutePlanStatus.Idle) {
            routeSheetView = RoutePlanSheetView.Summary
            plannerWarningsVisible = false
        }
    }
    val historyFlow =
        remember(container) {
            container.streamAccess.subscribe<List<RouteHistoryEntry>>(RoutePlannerContract.historyStream)
        }
    val recentRoutes by historyFlow.collectAsState(initial = emptyList())
    var turnIndex by remember(plan.selected) { mutableIntStateOf(0) }
    var turnRequest by remember(plan.selected) { mutableIntStateOf(0) }
    val turns = remember(plan.selected, strings) { routePlanTurns(plan, strings) }
    // Every route's profile (T-0404), read together: the cards compare the routes,
    // so a time or a climb known for only one of them would compare unlike values.
    // A cancelled read never replaces a newer one.
    val routeElevation = remember(container) { RouteElevation(container.elevationAccess) }
    var chartAxis by remember(plan.selected) { mutableStateOf(ElevationChartAxis.Distance) }
    val profiledOptions = remember(plan.options) { plan.options.map { it.geometry to it.arrivalEpochMillis } }
    var optionProfiles by remember(profiledOptions) { mutableStateOf(emptyList<ElevationProfile>()) }
    LaunchedEffect(profiledOptions) {
        optionProfiles =
            withContext(Dispatchers.Default) {
                plan.options.map { option -> routeElevation.profile(option) ?: ElevationProfile() }
            }
    }
    val routeProfile = optionProfiles.getOrNull(plan.selectedIndex) ?: ElevationProfile()
    // The route's surface and way-type strips (T-0406): the annotate pass cut
    // the route into edge runs with their attributes, and the strips read those
    // ends on the same profile the chart draws.
    var routeStretchList by remember(plan.selected) { mutableStateOf(emptyList<ElevationChartStretch>()) }
    LaunchedEffect(plan.selected, routeProfile) {
        routeStretchList =
            plan.selected
                ?.let { route -> withContext(Dispatchers.Default) { elevationChartStretches(routeProfile, route) } }
                .orEmpty()
    }
    val routeChart =
        remember(routeProfile, chartAxis, routeStretchList) {
            elevationChartState(routeProfile, chartAxis, stretches = routeStretchList)
        }
    // The slope-aware ETA (T-0407): the same profile the chart draws, and the
    // model's name beside the time. A missing profile keeps the engine's own
    // duration through the flat fallback.
    val routePreviewTimes =
        remember(optionProfiles, plan.options, plan.profile, strings) { routePreviewTimes(optionProfiles, plan, strings) }
    val routeAscents = remember(optionProfiles) { routeAscentMeters(optionProfiles) }
    // The track analysis panel (T-0404), opened by the control command or by
    // the selected track's card (T-0415).
    val analysisTrack by TrackAnalysisSession.track.collectAsState()
    // The track a tap selected (T-0415). The card reads the sidecar summary the
    // tap loaded, so a re-import or a colour change updates the same object.
    var selectedTrack by remember { mutableStateOf<StoredTrack?>(null) }
    var selectedSummary by remember { mutableStateOf<TrackSummary?>(null) }
    var selectedFolderName by remember { mutableStateOf<String?>(null) }
    // Loads a saved track and opens its map card. A tap on a drawn track and a
    // track tile in the chevron's sheet share this path.
    val openTrack: (String) -> Unit = { id ->
        scope.launch {
            val summary = container.tracks.summaries().firstOrNull { row -> row.id.value == id }
            when (val outcome = container.tracks.stored(TrackId(id))) {
                is Outcome.Success -> {
                    val stored = outcome.value
                    selectedTrack = stored
                    selectedSummary = summary
                    selectedFolderName =
                        (summary?.listId ?: stored.listId)?.let { listId ->
                            container.trackFolders.find(listId)?.name
                        }
                }

                is Outcome.Failure -> {
                    selectedTrack = null
                    selectedSummary = null
                    selectedFolderName = null
                    Log.w(TAG, "selected track not loaded: ${outcome.error}")
                }
            }
        }
    }
    // A Saved tile in the chevron's sheet opens the item's card. A place's card
    // moves the map itself; a track moves it to the track's start here.
    val openSavedTile: (SavedTileTarget) -> Unit = { target ->
        when (target) {
            is SavedTileTarget.Place -> {
                scope.launch { container.showSavedPlaceCard(target.place) }
            }

            is SavedTileTarget.Track -> {
                openTrack(target.id)
                target.center?.let { point -> scope.launch { centerOnSaved(surface, point) } }
            }
        }
    }
    // Following a track (T-0412): the card's Follow track action asks where to
    // start. The sheet keeps the position it opened with so its hints do not
    // jitter with every fix, and Start rebuilds the route from the fix of that
    // moment. The fix is read at the tap, not collected: collecting it would
    // recompose the screen on every fix.
    val followPositionNow: () -> GeoPoint? =
        remember(container) {
            {
                container.cameraModes.position.value
                    ?.position
            }
        }
    var followSheet by remember { mutableStateOf<FollowTrackSheetState?>(null) }
    // The share-sheet import's notice (T-0416) and the confirm that precedes it.
    val trackShareConfirmation by container.trackShare.confirmation.collectAsState()
    var analysisAxis by remember(analysisTrack) { mutableStateOf(ElevationChartAxis.Distance) }
    // The range the user dragged on the analysis chart (T-0405). The shell
    // reports distances; the engine answers with the statistics, so the chart
    // never recomputes a second model.
    var analysisRange by remember(analysisTrack) { mutableStateOf<ElevationChartRange?>(null) }
    val analysisProfile by
        produceState<ElevationProfile?>(null, analysisTrack) {
            val stored = analysisTrack
            if (stored == null) {
                value = null
                return@produceState
            }
            value = withContext(Dispatchers.Default) { ElevationProfiler().profile(stored.track) }
        }
    val analysisSummary = remember(analysisTrack) { analysisTrack?.let(::trackAnalysisSummary) }
    val analysisClimbs =
        remember(analysisProfile) {
            elevationChartClimbs(analysisProfile ?: ElevationProfile())
        }
    val analysisSelection =
        remember(analysisProfile, analysisRange) {
            elevationChartSelection(analysisProfile ?: ElevationProfile(), analysisRange)
        }
    val analysisChart =
        remember(analysisProfile, analysisAxis, analysisSelection, analysisClimbs) {
            elevationChartState(
                profile = analysisProfile ?: ElevationProfile(),
                axis = analysisAxis,
                selection = analysisSelection,
                climbs = analysisClimbs,
            )
        }
    // The route relation a tap selected (T-0420). Its chart is the analysis of
    // the assembled member ways, so it shares the track analysis engine and the
    // same chart; only the geometry source differs.
    var selectedRelation by remember { mutableStateOf<AssembledRoute?>(null) }
    val placeTap = remember(container) { container.placeTapLookup() }
    var relationTapSequence by remember { mutableIntStateOf(0) }
    val relationElevation =
        remember(container) {
            RelationElevation(container.elevationAccess) { message -> Log.i(TAG, message) }
        }
    val relationProfile by
        produceState<ElevationProfile?>(null, selectedRelation) {
            val route = selectedRelation
            value = null
            if (route != null) {
                value = withContext(Dispatchers.Default) { relationElevation.profile(route) }
            }
        }
    val relationChart =
        remember(relationProfile) {
            elevationChartState(relationProfile ?: ElevationProfile())
        }
    val relationSummary =
        remember(selectedRelation, relationProfile) {
            selectedRelation?.let { route -> relationAnalysisSummary(route, relationProfile) }
        }
    // One scan per produced route and profile (T-0409). The effect restarts on
    // a new selected route or a profile change, and a cancelled scan never
    // writes its result, so a late answer cannot replace a newer one.
    val warningCache =
        remember(container) {
            RouteWarningCache(
                scan = { route, profile -> container.routeWarnings.warnings(route, profile) },
                log = { message -> Log.i(TAG, message) },
            )
        }
    var warnings by remember { mutableStateOf(RouteWarningsSnapshot.Empty) }
    val warningRoute = remember(plan.selected) { plan.selectedRoute() }
    LaunchedEffect(warningRoute, plan.profile) {
        warnings =
            RouteWarningsSnapshot(
                route = warningRoute,
                profile = plan.profile,
                rows = warningCache.rows(warningRoute, plan.profile),
            )
    }
    val warningRows = warnings.rowsFor(warningRoute, plan.profile)
    LaunchedEffect(turnRequest) {
        if (turnRequest == 0) {
            return@LaunchedEffect
        }
        val step = routeTurnStep(turns, turnIndex) ?: return@LaunchedEffect
        surface.host.animateCamera(CameraUpdate(center = step.position)).onFailure { error ->
            Log.w(TAG, "turn not shown: $error")
        }
    }
    val unitStore by
        produceState<UnitSettings?>(null) {
            value = withContext(Dispatchers.IO) { container.unitSettings }
        }
    val units = unitStore?.units?.collectAsState()?.value ?: UnitSystem.Metric
    // The navigation engine publishes on every fix. This screen reads the
    // coarse gate below and nothing else, so a fix re-runs the navigation
    // overlay alone, not the map, the search, the planner and the track panels
    // behind it.
    val navigationFixture by container.navigationScreenFixture.state.collectAsState()
    val navigationActive by
        produceState(activeNavigationNow(container)) {
            combine(
                container.navigationScreenFixture.state,
                container.navigation.state,
                ::isNavigationActive,
            ).collect { active -> value = active }
        }
    // Guidance draws one line to follow; other coloured lines would compete with it.
    val shownRouteKinds =
        remember(hikingRoutesOn, cyclingRoutesOn, navigationActive) {
            buildSet {
                if (hikingRoutesOn && !navigationActive) add(MarkedRoute.Hiking)
                if (cyclingRoutesOn && !navigationActive) add(MarkedRoute.Cycling)
            }
        }
    LaunchedEffect(surface.host, shownRouteKinds) {
        withContext(Dispatchers.IO) {
            RouteRelationsMapController(
                mapHost = surface.host,
                load = { container.regionData.routeRelations() },
                visible = { shownRouteKinds },
                onLog = { message -> Log.i(TAG, message) },
            ).refresh()
        }
    }
    MapStatusBarOwner(container, activity, navigationActive, navigationFixture)
    // The bar and the widget grid follow the one published profile state, so a
    // trip that activates its profile changes both when the map is back.
    // The guidance camera belongs to the process, not this composition, so a
    // re-created Activity keeps the switches the user set for this trip. The
    // container collects navigation state into it; a fresh trip applies the
    // profile defaults in GuidanceStarter.
    val navigationCamera = container.navigationCamera
    var navigationWasActive by remember { mutableStateOf(false) }
    LaunchedEffect(navigationActive) {
        if (navigationActive) {
            navigationWasActive = true
        } else if (navigationWasActive) {
            navigationWasActive = false
            container.locationController.syncToHost()
            navigationCamera.resetCamera()
        }
    }
    val alertProfile by container.alertSettings.active.collectAsState()
    var navigationSheet by remember { mutableStateOf(NavigationSheet.Collapsed) }
    var alertsPageVisible by rememberSaveable { mutableStateOf(false) }
    var navigationDestination by rememberSaveable { mutableStateOf<String?>(null) }
    var navigationVias by rememberSaveable(
        stateSaver =
            listSaver(
                save = { labels -> labels },
                restore = { labels -> labels },
            ),
    ) { mutableStateOf(emptyList<String>()) }
    var cameraPanned by remember { mutableStateOf(false) }
    var panSequence by remember { mutableIntStateOf(0) }
    LaunchedEffect(navigationActive, navigationFixture) {
        if (!navigationActive) {
            navigationSheet = NavigationSheet.Collapsed
            alertsPageVisible = false
            cameraPanned = false
            navigationDestination = null
            navigationVias = emptyList()
        } else {
            navigationFixture?.let { fixture -> navigationSheet = fixture.sheet }
        }
    }
    val drawnRoute = remember(plan.selected) { plan.selectedRoute() }
    // The trip's route while navigating, the planned one otherwise. The state
    // stream is read inside the effect, so a fix does not recompose the screen;
    // only a route that actually changed redraws.
    val alternativeLines =
        remember(plan.options, plan.selectedIndex) {
            plan.options.filterIndexed { index, _ -> index != plan.selectedIndex }.map { it.geometry }
        }
    val routeDetailsShown = routeSheetView == RoutePlanSheetView.Details
    val drawnProfile = if (navigationActive) activeProfile.routeProfile else plan.profile
    val drawnColour = routeLineColour(LocalShellColors.current.profiles, drawnProfile)
    LaunchedEffect(container, surface.host, navigationActive, drawnRoute, alternativeLines, routeDetailsShown, drawnColour, dark) {
        val routes =
            if (navigationActive) {
                navigationRoutes(container.navigationScreenFixture.state, container.navigation.state)
            } else {
                flowOf<Route?>(null)
            }
        routes.distinctUntilChanged().collect { activeRoute ->
            container.routeLayer
                .draw(
                    mapRouteToDraw(navigationActive, activeRoute, drawnRoute),
                    routeLineDrawing(navigationActive, routeDetailsShown, dark),
                    drawnColour,
                    if (navigationActive) emptyList() else alternativeLines,
                ).onFailure { error -> Log.w(TAG, "route not drawn: $error") }
        }
    }
    LaunchedEffect(container, surface.host, navigationActive) {
        val lines = if (navigationActive) container.navigation.state.map(::approachLine) else flowOf(emptyList())
        lines.distinctUntilChanged().collect { points ->
            surface.host
                .setApproachLine(points)
                .onFailure { error -> Log.w(TAG, "approach line not drawn: $error") }
        }
    }
    val bottomChrome = LocalBottomChrome.current
    val statusBarPx by rememberUpdatedState(WindowInsets.statusBars.getTop(density))
    // The Stops editor is the tallest sheet, so the route is framed again when it opens or closes.
    LaunchedEffect(plan.generation, routeSheetView == RoutePlanSheetView.Stops) {
        if (plan.generation == 0L) {
            return@LaunchedEffect
        }
        logRoutePreferences(plan.profile, plan.overridePreferences != null, plan.preferences)
        boundsOf(plan.selected?.geometry)?.let { bounds ->
            fitAfterSheetSettles(
                insets = snapshotFlow { bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0 },
                camera = surface.host.camera,
            ) { sheetPx ->
                val cardPx = statusBarPx + with(density) { ROUTE_CARD_TOP_DP.dp.roundToPx() } + (routeCardHeightPx ?: 0)
                with(density) { surface.host.fitBounds(bounds, sheetPx.toDp().value, cardPx.toDp().value) }
                    .onFailure { error -> Log.w(TAG, "route not fitted: $error") }
            }
        }
    }
    val mapPans = remember { MutableStateFlow(0) }
    // An opened track takes the map: the lists it was opened from close, the
    // relation panel gives way, and the whole line is framed above the panel.
    LaunchedEffect(analysisTrack, surface.host) {
        val track = analysisTrack ?: return@LaunchedEffect
        selectedRelation = null
        TrackLibraryScreen.hide()
        FavouritesListsSession.hide()
        SettingsIndexSession.hide()
        widgetsSavedSheetOpen = false
        container.trackShare.notice.value
            ?.let { shown -> container.trackShare.dismiss(shown.sequence) }
        val bounds = boundsOf(track.followLine()) ?: return@LaunchedEffect
        container.cameraModes.free().onFailure { error -> Log.w(TAG, "following not stopped: $error") }
        fitAfterSheetSettles(
            insets = snapshotFlow { bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0 },
            camera = surface.host.camera,
            movement = mapPans,
        ) { sheetPx ->
            with(density) { surface.host.fitBounds(bounds, sheetPx.toDp().value, statusBarPx.toDp().value) }
                .onFailure { error -> Log.w(TAG, "track not fitted: $error") }
        }
    }
    // An opened place is drawn above its own card, and following stops
    // first, so the next fix does not pull the map back to the user.
    LaunchedEffect(placeCard?.position, surface.host) {
        val card = placeCard ?: return@LaunchedEffect
        val point = card.position ?: return@LaunchedEffect
        container.cameraModes.free().onFailure { error -> Log.w(TAG, "following not stopped: $error") }
        fitAfterSheetSettles(
            insets = snapshotFlow { bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0 },
            camera = surface.host.camera,
            movement = mapPans,
        ) { sheetPx ->
            val camera = surface.host.camera.value
            val zoom = placeZoom(camera.zoom, card.kind.takeUnless { card.saved })
            val center =
                with(density) { centerAboveSheet(camera.copy(zoom = zoom), point, sheetPx.toDp().value, widgetsBottomPx.toDp().value) }
            centerOnSaved(surface, center, zoom)
        }
    }
    val locationOn by rememberLocationOn(context)
    LaunchedEffect(locationOn) {
        if (locationOn) {
            locationOffNotice = null
        } else if (navigationActive) {
            locationOffNotice = LocationOffNotice(R.string.location_off_message)
        } else if (container.locationController.mode.value != CameraMode.Free) {
            locationOffNotice = LocationOffNotice(R.string.location_off_message)
            container.cameraModes.free().onFailure { error -> Log.w(TAG, "following not stopped: $error") }
        }
    }
    // T-0612: one Save path and one Start path. The planner sheet and the
    // read-only card over the map both call these lambdas, so neither view owns
    // a second action.
    val planStart: () -> Unit = start@{
        if (!isLocationOn(context)) {
            locationOffNotice = LocationOffNotice(R.string.location_off_start_message)
            return@start
        }
        scope.launch {
            val selected = plan.selected
            if (selected == null) {
                return@launch
            }
            val route =
                Route(
                    geometry = selected.geometry,
                    distanceMeters = selected.distanceMeters,
                    durationSeconds = selected.durationSeconds,
                    segments = selected.segments,
                    instructions = selected.instructions,
                )
            when (val outcome = container.guidance.start(route, plan.profile)) {
                is Outcome.Failure -> {
                    Toast
                        .makeText(context, guidanceStartFailureMessage(outcome.error), Toast.LENGTH_LONG)
                        .show()
                    Log.w(TAG, "route start failed: ${outcome.error}")
                }

                is Outcome.Success -> {
                    navigationDestination = plan.destination?.label?.takeIf { it.isNotBlank() }
                    navigationVias = plan.vias.map { it.label }
                    navigationSheet = NavigationSheet.Collapsed
                    invokePlannerCommand(container, RoutePlannerContract.clear, JsonObject(emptyMap()))
                }
            }
        }
    }
    val planSave: () -> Unit = {
        scope.launch {
            when (val result = saveRoute(container.tracks, plan)) {
                is RouteSaveResult.Saved -> {
                    Toast
                        .makeText(context, strings.resolve(ROUTE_SAVED_KEY), Toast.LENGTH_SHORT)
                        .show()
                }

                is RouteSaveResult.Failed -> {
                    Log.w(TAG, "route save failed: ${result.error}")
                    Toast
                        .makeText(
                            context,
                            strings.resolve(ROUTE_SAVE_FAILED_KEY, listOf(result.error.toString())),
                            Toast.LENGTH_LONG,
                        ).show()
                }
            }
        }
    }
    val plannerSheetShown = routePlanSheetShown(plan.status)
    val routeCardShown = !navigationActive && routeSummaryCardShown(plan)
    val bottomSheetShown =
        !navigationActive &&
            (
                plannerSheetShown ||
                    selectedTrack != null ||
                    (selectedRelation != null && relationSummary != null) ||
                    (analysisTrack != null && analysisSummary != null) ||
                    followSheet != null
            )
    val layersSheetShown = layersOpen && !bottomSheetShown && !searchExpanded
    val sheetOpen =
        mapSheetOpen(
            widgetsSheetOpen = widgetsSavedSheetOpen,
            layersSheetShown = layersSheetShown,
            bottomSheetShown = bottomSheetShown,
            sheetReachPx = bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0,
        )
    val dismissLayers: () -> Unit = { layersOpen = false }
    val closePlan: () -> Unit = {
        scope.launch {
            invokePlannerCommand(container, RoutePlannerContract.clear, JsonObject(emptyMap()))
        }
    }
    val plannerBackView = routePlanBackView(routeSheetView)
    val backFromLayoutSheet: () -> Unit = {
        widgetsSavedSheetOpen = layoutSheet?.fromHalfSheet == true
        layoutSheet = null
    }
    // The query is newer than any keystroke still on its way to the session.
    val clearSearch: () -> Unit = {
        searchExpanded = false
        searchClears += 1
        scope.launch {
            container.commandBus
                .invoke(SEARCH_SCREEN_COMMAND, buildJsonObject { put("clear", true) })
                .onFailure { error -> Log.w(TAG, "search clear failed: $error") }
        }
    }
    // The search led to this trip, so its pins do not come back after it.
    LaunchedEffect(navigationActive) { if (navigationActive) clearSearch() }
    // Results stay on the map after their card closes; Back removes them before it leaves the app.
    BackHandler(enabled = !navigationActive && !searchExpanded && searchState.hits.isNotEmpty(), onBack = clearSearch)
    val selectedPoint by container.selectedPoint.point.collectAsState()
    BackHandler(enabled = !navigationActive && selectedPoint != null) { container.selectedPoint.clear() }
    // Full-screen destinations are composed later, so their Back handlers win.
    val backOverlayShown = layoutSheet != null || widgetsSavedSheetOpen || searchExpanded || plannerSheetShown || layersSheetShown
    BackHandler(enabled = !navigationActive && backOverlayShown) {
        when {
            layoutSheet != null -> backFromLayoutSheet()
            widgetsSavedSheetOpen -> widgetsSavedSheetOpen = false
            searchExpanded -> clearSearch()
            plannerSheetShown && plannerWarningsVisible -> plannerWarningsVisible = false
            plannerSheetShown && plannerBackView != null -> routeSheetView = plannerBackView
            plannerSheetShown -> closePlan()
            layersSheetShown -> dismissLayers()
        }
    }
    val sheetReachPx = bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0
    val bottomMarks = bottomMarkInsets(layout.arc, navigationActive, bottomSheetShown || sheetReachPx > 0)
    var creditReachPx by remember { mutableIntStateOf(0) }
    var creditLinePx by remember { mutableIntStateOf(0) }
    var creditMarkPx by remember { mutableIntStateOf(0) }
    val creditMark = with(density) { creditMarkPx.toDp() }
    val creditCardOpen = creditMarkPx > creditLinePx
    val statusBar = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val topEdge =
        routeCardHeightPx?.takeIf { routeCardShown }?.let { height ->
            statusBar + ROUTE_CARD_TOP_DP.dp + with(density) { height.toDp() }
        } ?: statusBar
    // The place card dims the map and a tap there closes it, so it keeps room for the
    // line only. The planner sheet leaves the map usable: the open credit card keeps
    // its closing line above it.
    val placeCardReserve = sheetTopReserve(topEdge, with(density) { creditLinePx.toDp() })
    val plannerReserve = sheetTopReserve(topEdge, creditMark)
    val widgetsBottom = with(density) { widgetsBottomPx.toDp() }
    val creditInset = with(density) { (LocalBottomChrome.current?.insetPx ?: 0).toDp() + MAP_CREDIT_CLEARANCE_DP.dp }
    val screenHeight = with(density) { viewport.height.toDp() }
    val creditSheetFloor = screenHeight - with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val creditOpenHeight =
        creditMaxOpenHeight(
            topEdge = topEdge,
            floor = if (sheetReachPx > 0) creditSheetFloor else screenHeight - creditInset - bottomMarks.credit,
            shared = sheetReachPx > 0 || navigationActive,
        )
    // Without the arc, the rail and the scale bar stand at the bottom end.
    val creditOpenToEnd = !navigationActive && (layout.arc || sheetReachPx > 0)
    // Without a sheet only the open credit card needs the widgets' place: pushed below tall
    // widgets, its closing line slid under the bottom bar.
    val creditNeedsWidgets =
        (sheetReachPx > 0 || creditCardOpen) &&
            widgetsYieldToCredit(
                widgetsBottom = widgetsBottom,
                creditMark = creditMark,
                creditFloor =
                    screenHeight - if (sheetReachPx > 0) with(density) { sheetReachPx.toDp() } else creditInset + bottomMarks.credit,
            )
    // A planned route needs the whole map between its card and its sheet.
    val widgetsYield = creditNeedsWidgets || (routeCardShown && !isEditing)
    // The credit never rises into the widget grid (round 10 P2, font 2.0).
    val marksTopLimit =
        when {
            navigationActive -> 0.dp
            widgetsYield -> topEdge + CREDIT_MIN_GAP_DP.dp
            else -> widgetsBottom + WIDGET_GRID_GAP_DP.dp
        }
    // The open Stops editor takes a tapped point or a result as one more stop.
    val pickingStop = plannerSheetShown && plan.pickingRole == null && routeSheetView == RoutePlanSheetView.Stops
    val addStop: (RoutePlanPoint) -> Unit = { stop ->
        scope.launch { invokePlannerCommand(container, RoutePlannerContract.addVia, routeStopParams(stop)) }
    }
    val selectHit: (String) -> Unit = { placeId ->
        val hit = searchState.hits.firstOrNull { it.id == placeId }
        val role = plan.pickingRole
        if (hit != null && role != null) {
            clearSearch()
            scope.launch {
                setPlanPoint(container, role, hit.position, label = placeTitle(hit.name, hit.kind, strings))
            }
        } else if (hit != null && pickingStop) {
            clearSearch()
            addStop(RoutePlanPoint(hit.position, placeTitle(hit.name, hit.kind, strings).orEmpty()))
        } else {
            // The other results stay on the map under the card.
            searchExpanded = false
            scope.launch {
                // An opened card moves the map itself. A coordinate row has no
                // record behind it, so its card holds the point alone (T-0206).
                if (hit != null && hit.isCoordinate) {
                    PlaceCardSession.show(pointCard(hit.position))
                }
                // An online row has no offline record either, so its card is
                // built from the hit itself and makes no details call (T-0212).
                // An offline card opens the section that produced the hit,
                // which may not be the active one.
                if (hit != null && !hit.isCoordinate) {
                    val shown =
                        if (hit.source == PlaceSource.ONLINE) {
                            container.showPlaceCard(hit)
                        } else {
                            container.showPlaceCard(hit.regionBuild, placeId)
                        }
                    shown.onFailure { error ->
                        Log.w(TAG, "search result card failed: $error")
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().onSizeChanged { viewport = it }) {
        MapSurfaceView(
            surface = surface,
            modifier = Modifier.fillMaxSize(),
            creditBottomInset = creditInset + bottomMarks.credit,
            marksTopLimit = marksTopLimit,
            creditMaxOpenHeight = creditOpenHeight,
            creditOpenToEnd = creditOpenToEnd,
            onCreditReach = { reach -> creditReachPx = reach },
            onCreditLineHeight = { height -> creditLinePx = height },
            onCreditMarkHeight = { height -> creditMarkPx = height },
            pins = {
                // A planned route owns the map, except while the user picks one
                // of its points from the results.
                if (!navigationActive && (!plannerSheetShown || plan.pickingRole != null || pickingStop)) {
                    SearchPins(
                        surface = surface,
                        state = searchState,
                        viewport = viewport,
                        anchorOffset = screenOffset,
                        openedPlace = placeCard?.position,
                        strings = strings,
                        onSelect = selectHit,
                    )
                }
                if (!navigationActive) {
                    // The selected point keeps its pin after its card closes, as long as its distance shows.
                    val pinned = placeCard ?: selectedPoint?.takeUnless { plannerSheetShown }?.let { remember(it) { pointCard(it) } }
                    pinned?.let { MapPlacePin(surface, it, viewport, screenOffset) }
                }
            },
            distanceByTap = container.distanceByTap,
            onDistanceMeasured = { meters -> distance = MapDistance.readout(meters) },
            onPointSelected = { point ->
                val role = plan.pickingRole
                if (pickingStop) {
                    addStop(RoutePlanPoint(point))
                } else if (role == null) {
                    container.selectedPoint.select(point)
                    // The planner's sheet and guidance have no room for a card.
                    if (!navigationActive && !plannerSheetShown) {
                        PlaceCardSession.show(pointCard(point))
                    }
                } else {
                    scope.launch { setPlanPoint(container, role, point, label = null) }
                }
            },
            onManualPan = {
                mapPans.value += 1
                if (navigationActive) {
                    cameraPanned = true
                    panSequence += 1
                    navigationCamera.onManualPan()
                } else if (container.locationController.mode.value != CameraMode.Free) {
                    // The user looks elsewhere; following would pull the map back at once.
                    scope.launch {
                        container.cameraModes.free().onFailure { error -> Log.w(TAG, "following not stopped: $error") }
                    }
                }
            },
            onTap = tap@{ point ->
                // The picking hint names a tap, so a normal tap sets the
                // point just like the long press above (T-0612). A long press
                // stays as an alternative and never reaches this handler.
                val pickingRole = plan.pickingRole
                if (pickingRole != null) {
                    scope.launch { setPlanPoint(container, pickingRole, point, label = null) }
                    return@tap
                }
                if (pickingStop) {
                    addStop(RoutePlanPoint(point))
                    return@tap
                }
                relationTapSequence += 1
                val tapSequence = relationTapSequence
                val scale = metresPerDp(point, cameraNow().zoom)
                scope.launch {
                    // An icon under the finger wins over a line that runs under
                    // it, and a line under the finger over an icon beside it.
                    // Online tiles can hide the icons, so the line goes first there.
                    val places = if (navigationActive || plannerSheetShown) emptyList() else surface.host.placesAt(point)
                    val (under, beside) =
                        places.partition { place ->
                            !onlineTilesEnabled && distanceMeters(place.position, point) <= TrackTap.TAP_TOLERANCE_DP * scale
                        }

                    /** Whether this tap is done: its place card opens, or a newer tap took over. */
                    suspend fun openPlace(icons: List<RenderedPlace>): Boolean {
                        val place = icons.firstNotNullOfOrNull { placeTap.find(it) }
                        if (tapSequence != relationTapSequence) {
                            return true
                        }
                        if (place != null) {
                            container.showPlaceCard(place.section, place.placeId).onFailure { error ->
                                Log.w(TAG, "tapped place card failed: $error")
                            }
                        }
                        return place != null
                    }
                    if (openPlace(under)) {
                        return@launch
                    }
                    val id =
                        TrackTap.hit(
                            tracks = container.tracks.drawn.value,
                            tap = point,
                            metresPerDp = scale,
                        )

                    if (id != null) {
                        selectedRelation = null
                        openTrack(id)
                    } else {
                        selectedTrack = null
                        selectedSummary = null
                        selectedFolderName = null
                        val outcome = withContext(Dispatchers.IO) { container.regionData.routeRelations() }
                        if (tapSequence != relationTapSequence) {
                            return@launch
                        }
                        when (outcome) {
                            is Outcome.Failure -> {
                                selectedRelation = null
                                Log.w(TAG, "route relations not read for a tap: ${outcome.error}")
                                openPlace(beside)
                            }

                            is Outcome.Success -> {
                                val hit =
                                    withContext(Dispatchers.Default) {
                                        RouteRelationTap.hit(
                                            routes = RouteRelationsGeometry.assemble(outcome.value.only(shownRouteKinds)),
                                            tap = point,
                                            metresPerDp = scale,
                                        )
                                    }
                                selectedRelation = hit
                                if (hit != null) {
                                    TrackAnalysisSession.hide()
                                } else {
                                    openPlace(beside)
                                }
                            }
                        }
                    }
                }
            },
        )
        if (!styleDrawn && !mapDrawn) {
            Box(Modifier.fillMaxSize().background(LocalShellColors.current.map))
        }
        if (!navigationActive) {
            WidgetGridHost(
                container = container,
                strings = strings,
                units = units,
                isEditing = isEditing,
                pointShown = placeCard == null,
                onOpenPicker = { layoutSheet = LayoutSheetOpen(MapLayoutTab.Widgets) },
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(
                            start = BAR_PADDING_DP.dp,
                            top = widgetGridTopInset(routeCardHeightPx.takeIf { routeCardShown }?.let { with(density) { it.toDp() } }),
                            end = controlBarEndInset(with(density) { controlBarWidthPx.toDp() }),
                        ).onGloballyPositioned { grid -> widgetsBottomPx = grid.boundsInRoot().bottom.roundToInt() }
                        .placedWhen(!widgetsYield),
            )
        }
        // T-0612: the read-only card over the map holds the route's ends only.
        // Its measured height moves the widget grid below it.
        if (routeCardShown && !searchExpanded) {
            RouteSummaryCardContent(
                card = routeSummaryCard(shownPlan),
                strings = strings,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(
                            start = BAR_PADDING_DP.dp,
                            top = ROUTE_CARD_TOP_DP.dp,
                            end = BAR_PADDING_DP.dp,
                        ).onSizeChanged { routeCardHeightPx = it.height },
            )
        }
        val bottomInsets = mapBottomInsets(layout.arc)
        val navigationBarPx = WindowInsets.navigationBars.getBottom(density)
        val creditLift = with(density) { (creditReachPx - navigationBarPx).toDp().coerceAtLeast(0.dp) }
        // A sheet covers the map the bar measures, so the scale bar would only
        // sit on the sheet's own controls. It returns when the sheet closes.
        if (!navigationActive && !searchExpanded && (bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0) == 0) {
            MapScaleOverlay(
                surface = surface,
                settings = unitStore,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end =
                                if (layout.arc) {
                                    BAR_PADDING_DP.dp
                                } else {
                                    controlBarEndInset(with(density) { controlBarWidthPx.toDp() })
                                },
                            bottom =
                                maxOf(
                                    bottomInsets.scaleBarDp.dp,
                                    if (density.fontScale >= SCALE_BAR_ABOVE_CREDIT_FONT_SCALE) creditLift + CREDIT_MIN_GAP_DP.dp else 0.dp,
                                ),
                        ),
            )
        }
        val layersButton: @Composable () -> Unit = {
            LayersButton(
                open = layersOpen,
                onToggle = {
                    searchExpanded = false
                    layersOpen = !layersOpen
                },
            )
        }
        // The arc has no place for Layers, so it centres over the bar. The bar is
        // composed below, so Layers must clear it through this inset.
        if (layout.arc && !navigationActive && !bottomSheetShown) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = bottomInsets.layersDp.dp),
            ) {
                layersButton()
            }
        }
        if (mapControlsShown(navigationActive, plan.status, sheetOpen || searchExpanded, creditCardOpen)) {
            val dispatchMapButton: (CommandId, JsonObject) -> Unit = dispatch@{ id, params ->
                // The follow button would claim a position that Android never gives.
                if (id == MapControlCommands.FOLLOW && cameraMode == CameraMode.Free && !isLocationOn(context)) {
                    locationOffNotice = LocationOffNotice(R.string.location_off_message)
                    return@dispatch
                }
                dispatchLayoutButton(
                    id = id,
                    parameters = params,
                    invokeCommand = { command, commandParams ->
                        scope.launch {
                            container.commandBus.invoke(command, commandParams).onFailure { error ->
                                Log.w(TAG, "control $command failed: $error")
                                if (error == AppError.PermissionDenied) {
                                    Toast.makeText(context, R.string.location_permission_denied, Toast.LENGTH_LONG).show()
                                }
                            }
                            if (command == RoutePlannerContract.begin) {
                                fillPlanEnds(container, from = lastFix?.position, to = container.selectedPoint.point.value)
                            }
                        }
                    },
                    openSaved = { FavouritesListsSession.show() },
                    openTracks = { TrackLibraryScreen.show() },
                )
            }
            MapControlBar(
                slots = controlBarButtons,
                labels = controlBarTexts,
                isEditing = isEditing,
                arc = layout.arc,
                onInvoke = { id -> dispatchMapButton(id, JsonObject(emptyMap())) },
                onAdd = { layoutSheet = LayoutSheetOpen(MapLayoutTab.Buttons) },
                onEditingChange = { editing ->
                    isEditing = editing
                    if (!editing) {
                        layoutSheet = null
                    }
                },
                zoomSlider = zoomSlider,
                onZoomChange = dispatchZoom,
                onZoomStep = stepZoom,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .aboveBottomSheet()
                        .padding(
                            end = BAR_PADDING_DP.dp,
                            bottom = (if (layout.arc) ARC_BOTTOM_CLEARANCE_DP else bottomInsets.layersDp).dp,
                        ).onSizeChanged { controlBarWidthPx = it.width },
                zoomSlot = layout.slots.indexOfFirst { it == MapControlCommands.ZOOM_IN || it == MapControlCommands.ZOOM_OUT },
                layers = layersButton,
            )
            MapQuickAccessButton(
                button = layout.quickAccess?.let { binding -> controlButton(binding.command, context, cameraMode, headingKnown) },
                isEditing = isEditing,
                emptyDescription = stringResource(ShellStrings.string.map_layout_quick_access_description),
                onClick = {
                    val binding = layout.quickAccess
                    if (isEditing || binding == null) {
                        layoutSheet = LayoutSheetOpen(MapLayoutTab.Buttons)
                    } else {
                        dispatchMapButton(binding.command, binding.parameters)
                    }
                },
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .aboveBottomSheet()
                        .padding(start = BAR_PADDING_DP.dp, bottom = maxOf(bottomInsets.layersDp.dp, creditLift + CREDIT_MIN_GAP_DP.dp)),
            )
        }
        // The approved single bar: Search, the three pinned dots and the grid,
        // then the chevron. It owns the one bottom-chrome reach. Settings moved
        // to the chevron's sheet footer, so no second bottom row is composed.
        if (!navigationActive && profilesPage == null && (bottomChrome?.reachOf(BOTTOM_SHEET_KEY) ?: 0) == 0) {
            MapBottomBar(
                chromeKey = PROFILE_SWITCH_KEY,
                searchLabel = stringResource(ShellStrings.string.search_title),
                searchText = stringResource(ShellStrings.string.map_bar_search),
                sheetLabel = sheetOpenLabel,
                active = profile,
                onOpenSearch = { searchExpanded = true },
                onSelectProfile = container.activeProfile::activate,
                onOpenAllProfiles = { ProfilesScreenSession.show() },
                onOpenSheet = {
                    FavouritesListsSession.hide()
                    widgetsSavedSheetOpen = true
                },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = BAR_PADDING_DP.dp)
                        .padding(bottom = BAR_PADDING_DP.dp)
                        .offset(y = PROFILE_SWITCH_DROP_DP.dp),
            )
        }
        if (!navigationActive) {
            layoutSheet?.let { open ->
                val tab = open.tab
                MapLayoutSheet(
                    content = layoutSheetContent(layout, widgetState.layout, strings),
                    tab = tab,
                    labels = layoutSheetLabels,
                    quickAccessTitle = layoutQuickAccessTitle(layout, strings),
                    arc = layout.arc,
                    onTab = { selected -> layoutSheet = open.copy(tab = selected) },
                    onItem = { item ->
                        if (tab == MapLayoutTab.Widgets) {
                            GridWidget.fromStorageKey(item.key)?.let { widget ->
                                widgetController.edit { current ->
                                    if (item.shown) current.remove(widget) else current.add(widget)
                                }
                            }
                        } else {
                            val id = CommandId(item.key)
                            layoutController.edit { current ->
                                if (item.shown) current.remove(id) else current.place(id)
                            }
                        }
                    },
                    onQuickAccess = { key ->
                        layoutController.edit { current ->
                            current.copy(quickAccess = key?.let { QuickAccessButton(CommandId(it)) })
                        }
                    },
                    onArc = { on -> layoutController.edit { current -> current.copy(arc = on) } },
                    editing = isEditing,
                    onEditingChange = { editing ->
                        isEditing = editing
                        layoutSheet = null
                    },
                    onClose = { layoutSheet = null },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        // The switcher reports its own reach, which includes the navigation bar.
        // Banners keep their navigation padding and add only what the switcher
        // occupies above it, so a notice never lands on top of the bar. A
        // centred Layers button and the credit line lift them further, so a
        // notice never covers either.
        val switcherLift =
            with(density) {
                ((bottomChrome?.reachOf(PROFILE_SWITCH_KEY) ?: 0) - navigationBarPx).toDp().coerceAtLeast(0.dp)
            }
        val loadNotice = mapLoadNotice(bundle.sources.hasMapData, mapDrawn)
        // Beside the controls, not over them: the card stays as long as the map is empty.
        val emptyMapCard =
            Modifier
                .align(Alignment.Center)
                .padding(
                    start = BAR_PADDING_DP.dp,
                    end =
                        if (layout.arc) {
                            BAR_PADDING_DP.dp + THUMB_ARC_WIDTH + WIDGET_GRID_GAP_DP.dp
                        } else {
                            controlBarEndInset(with(density) { controlBarWidthPx.toDp() })
                        },
                )
        if (!navigationActive && loadNotice == MapLoadNotice.NoMapData) {
            EmptyMapCard(
                text = stringResource(MapLoadNotice.NoMapData.text),
                button = stringResource(R.string.map_no_data_download),
                onDownload = DownloadsScreenSession::show,
                modifier = emptyMapCard,
            )
        } else if (!navigationActive && !sheetOpen && !searchExpanded && placeCard == null && !onlineTilesEnabled) {
            UncoveredPlaceCard(container, bundle.sources, emptyMapCard)
        }
        val noticesBottom =
            maxOf(
                BAR_PADDING_DP.dp + switcherLift + BANNER_STACK_GAP_DP.dp,
                if (!navigationActive && !bottomSheetShown) bottomInsets.noticesDp.dp else 0.dp,
                creditLift + BANNER_STACK_GAP_DP.dp,
            )
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = noticesBottom),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BANNER_STACK_GAP_DP.dp),
        ) {
            if (!navigationActive) {
                distance?.let { shown ->
                    GlassNotice(text = formatDistance(context, shown), modifier = Modifier)
                    LaunchedEffect(shown) {
                        delay(DISTANCE_BADGE_MILLIS)
                        distance = null
                    }
                }
            }
            if (!navigationActive) {
                loadNotice?.takeIf { it != MapLoadNotice.NoMapData }?.let { notice ->
                    GlassNotice(text = stringResource(notice.text), modifier = Modifier)
                }
            }
            bundle.sources.regionProblem?.let { problem ->
                RegionProblemBanner(
                    text = stringResource(R.string.map_region_needs_redownload),
                    modifier = Modifier,
                )
                LaunchedEffect(problem) {
                    Log.w(
                        TAG,
                        "region-needs-redownload region=${bundle.sources.problemRegion ?: "unknown"} problem=$problem",
                    )
                }
            }
            if (!navigationActive && !libraryVisible) {
                TrackShareNotice(container, strings, Modifier.padding(horizontal = NO_MAP_PADDING_DP.dp))
            }
        }
        val devToolsPanel = container.devToolsPanel
        if (devToolsVisible && !navigationActive && devToolsPanel != null) {
            // A fixed middle-left anchor keeps the debug tools above the bottom
            // controls and clear of their changing reach. Sheets compose later
            // and cover it, so it never moves as they open (T-0612). The end
            // padding keeps it beside the thumb arc: a panel over "Plan a
            // route" took that button's tap and started the device check.
            devToolsPanel(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = BAR_PADDING_DP.dp, end = BAR_PADDING_DP.dp + THUMB_ARC_WIDTH + WIDGET_GRID_GAP_DP.dp),
            )
        }
        if (!navigationActive) {
            val setOnlineSearch: (Boolean) -> Unit = { enabled ->
                scope.launch {
                    container.setOnlineSearchEnabled(enabled).onFailure { error ->
                        Log.w(TAG, "online search switch failed: $error")
                    }
                }
            }
            val searchScreen = LocalConfiguration.current
            val originNow = { searchOrigin(cameraNow(), lastFix?.position, searchScreen.screenWidthDp, searchScreen.screenHeightDp) }
            SearchOverlay(
                surface = surface,
                state = searchState,
                expanded = searchExpanded,
                showCollapsedField = false,
                onExpandedChange = { searchExpanded = it },
                onQueryChange = { text ->
                    searchSequence[0] += 1
                    val sequence = searchSequence[0]
                    scope.launch {
                        container.commandBus
                            .invoke(
                                SEARCH_SCREEN_COMMAND,
                                searchKeystrokeParams(
                                    query = text,
                                    sequence = sequence,
                                    limit = SearchScreenSession.DEFAULT_LIMIT,
                                    position = originNow(),
                                ),
                            ).onFailure { error ->
                                if (error != AppError.Cancelled) {
                                    Log.w(TAG, "search keystroke failed: $error")
                                }
                            }
                    }
                },
                onSelect = selectHit,
                onSubmit = { text ->
                    searchSequence[0] += 1
                    val sequence = searchSequence[0]
                    scope.launch {
                        container.commandBus
                            .invoke(
                                SEARCH_SCREEN_COMMAND,
                                searchSubmitParams(
                                    query = text,
                                    sequence = sequence,
                                    limit = SearchScreenSession.DEFAULT_LIMIT,
                                    position = originNow(),
                                ),
                            ).onFailure { error ->
                                if (error != AppError.Cancelled) {
                                    Log.w(TAG, "search submit failed: $error")
                                }
                            }
                    }
                },
                onPick = { text ->
                    val forPlan = plan.pickingRole != null || pickingStop
                    scope.launch {
                        container.commandBus
                            .invoke(
                                SEARCH_SCREEN_COMMAND,
                                searchPickParams(
                                    query = text,
                                    limit = SearchScreenSession.DEFAULT_LIMIT,
                                    position = originNow(),
                                ),
                            ).onFailure { error -> Log.w(TAG, "search pick not recorded: $error") }
                        // The pick searches its own name again. The plan has its point, so no pins stay.
                        if (forPlan) clearSearch()
                    }
                },
                onClear = {
                    scope.launch {
                        container.commandBus
                            .invoke(SEARCH_SCREEN_COMMAND, buildJsonObject { put("clear", true) })
                            .onFailure { error -> Log.w(TAG, "search clear failed: $error") }
                    }
                },
                onlineSearchEnabled = onlineSearchEnabled,
                positionAllowed = positionAllowed,
                strings = strings,
                resetKey = searchClears,
                openStates = openStates,
                openNow = openNow,
                onOpenNowChange = { openNow = it },
                distanceOrigin = lastFix?.position,
                recentSearches = recentSearches,
                onClearRecent = {
                    recentSearches = emptyList()
                    scope.launch {
                        container.commandBus
                            .invoke(SEARCH_HISTORY_CLEAR_COMMAND, JsonObject(emptyMap()))
                            .onFailure { error -> Log.w(TAG, "search history not cleared: $error") }
                    }
                },
                onEnableOnlineSearch = { setOnlineSearch(true) },
                onDisableOnlineSearch = { setOnlineSearch(false) },
                onAllowPosition = { allowed ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            container.onlineSearchSettings.setPositionAllowed(allowed)
                        }.onFailure { error ->
                            Log.w(TAG, "position allowance not saved: $error")
                        }
                    }
                },
                onOpenDownloads = {
                    searchExpanded = false
                    DownloadsScreenSession.show()
                },
            )
        }
        if (!navigationActive) {
            BackHandler(enabled = placeCard != null) { PlaceCardSession.hide() }
            PlaceCardHost(
                card = placeCard,
                strings = strings,
                profile = activeProfile.routeProfile,
                modeIcon = routeProfilePainter(activeProfile.routeProfile),
                saved = rememberPlaceCardSaved(container, placeCard),
                topReserve = placeCardReserve,
                // The camera sits on the opened place, so without a fix the
                // card shows no distance.
                origin = lastFix?.position,
                units = units,
                onClose = { PlaceCardSession.hide() },
                onAction = { link ->
                    when (val launched = container.platformActions.launch(link)) {
                        is Outcome.Failure -> {
                            Log.w(TAG, "place card action ${link.action} failed: ${launched.error}")
                            Toast.makeText(context, strings.resolve(PLACE_ACTION_FAILED_KEY), Toast.LENGTH_LONG).show()
                        }

                        is Outcome.Success -> {
                            // From Android 13 the system itself confirms a copy.
                            if (link.action == PlaceCardAction.COPY_COORDINATES && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                Toast.makeText(context, strings.resolve(PLACE_COPIED_KEY), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onRoute = {
                    val place = placeCard
                    val position = place?.position
                    if (position != null) {
                        PlaceCardSession.hide()
                        // The point is the plan's destination now.
                        if (position == selectedPoint) container.selectedPoint.clear()
                        // The card timed the walk from this fix, so the plan starts there.
                        // The destination goes first: one undo then asks for another start.
                        val from = lastFix?.position
                        scope.launch {
                            setPlanPoint(container, RoutePlanRole.Destination, position, label = place.name)
                            if (from != null) {
                                PlanFromPosition.set(from)
                                setPlanPoint(container, RoutePlanRole.Start, from, label = null)
                            }
                        }
                    }
                },
                onOpenSaved = { FavouritesListsSession.show() },
                onSave = {
                    placeCard?.let { place ->
                        scope.launch {
                            val barePoint = shownCard?.run { placeTitle(name, kind, strings) } == null
                            val saved = if (barePoint) place.copy(name = null) else place
                            savePlaceCard(container.commandBus, saved) { container.favourites }.onFailure { error ->
                                Log.w(TAG, "place card save failed: $error")
                                Toast.makeText(context, strings.resolve(PLACE_SAVE_FAILED_KEY), Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
            )
        }
        // Layers is modal over the map chrome, including the search pill and debug tools.
        if (!navigationActive && layersSheetShown) {
            val setLayer: (LayerSwitch, Boolean) -> Unit = { layer, enabled ->
                scope.launch {
                    withContext(Dispatchers.IO) { layer.setEnabled(enabled) }
                        .onFailure { error -> Log.w(TAG, "layer switch not saved: $error") }
                }
            }
            LayersSheet(
                paneTitle = stringResource(LayersStrings.string.layers_panel_button),
                closeLabel = stringResource(ShellStrings.string.layers_sheet_close),
                onDismiss = dismissLayers,
            ) {
                LayerSection(title = stringResource(LayersStrings.string.layers_panel_style_title)) {
                    val styles = MapStyleChoice.entries
                    LayerStyleChoices(
                        rows = styles.map { choice -> choice.layerStyleRow(styleChoice) },
                        onSelect = { index ->
                            scope.launch {
                                withContext(Dispatchers.IO) { container.mapStyleSettings.select(styles[index]) }
                                    .onFailure { error -> Log.w(TAG, "map style not saved: $error") }
                            }
                        },
                    )
                }
                LayerSection(title = stringResource(LayersStrings.string.layers_panel_overlays)) {
                    if (contoursPluginOn) {
                        LayerToggle(
                            label = stringResource(ContourStrings.string.map_contours_toggle),
                            icon = rememberVectorPainter(ShellIcons.Contours),
                            iconTint = windowColors.categories.contours,
                            checked = contoursEnabled,
                            onChange = { enabled -> setLayer(container.contoursSettings, enabled) },
                        )
                    }
                    LayerToggle(
                        label = stringResource(RouteRelationStrings.string.route_relations_hiking),
                        hint = stringResource(RouteRelationStrings.string.route_relations_hiking_hint),
                        icon = painterResource(ProfileIcons.drawable.ic_profile_hike),
                        iconTint = windowColors.categories.hiking,
                        checked = hikingRoutesOn,
                        onChange = { enabled -> setLayer(container.hikingRoutes, enabled) },
                    )
                    LayerToggle(
                        label = stringResource(RouteRelationStrings.string.route_relations_cycling),
                        hint = stringResource(RouteRelationStrings.string.route_relations_cycling_hint),
                        icon = painterResource(ProfileIcons.drawable.ic_profile_bike),
                        iconTint = windowColors.categories.coffee,
                        checked = cyclingRoutesOn,
                        onChange = { enabled -> setLayer(container.cyclingRoutes, enabled) },
                    )
                }
                val configuration = LocalConfiguration.current
                val rasterFreeBytes by produceState<Long?>(null, rasterAreaState) {
                    value = withContext(Dispatchers.IO) { container.rasterAreas.freeBytesNow() }
                }
                val customTilesRejected = stringResource(RasterStrings.string.map_raster_custom_rejected)
                RasterLayerPanel(
                    modifier = Modifier.fillMaxWidth(),
                    areaModel =
                        RasterAreaSectionModel(
                            items = remember(rasterAreaPacks) { container.rasterAreas.items() },
                            areasShown = rasterLayer.areasShown,
                            state = rasterAreaState,
                            onlineEnabled = onlineTilesEnabled,
                            source = rasterLayer.source,
                            viewBounds =
                                remember(layersOpen, configuration.screenWidthDp, configuration.screenHeightDp) {
                                    viewportBounds(
                                        cameraNow(),
                                        configuration.screenWidthDp,
                                        configuration.screenHeightDp,
                                    )
                                },
                            freeBytes = rasterFreeBytes,
                        ),
                    areaActions =
                        RasterAreaSectionActions(
                            onAreasShownChange = { shown ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { container.rasterSettings.setAreasShown(shown) }
                                        .onFailure { error -> Log.w(TAG, "offline areas switch not saved: $error") }
                                }
                            },
                            onDownload = container.rasterAreas::start,
                            onCancel = container.rasterAreas::cancel,
                            onDelete = { id -> scope.launch { container.rasterAreas.remove(id) } },
                            onAcknowledge = container.rasterAreas::acknowledge,
                        ),
                    onPresetChange = { id ->
                        scope.launch {
                            withContext(Dispatchers.IO) { container.rasterSettings.usePreset(id) }
                                .onFailure { error -> Log.w(TAG, "online tiles source not saved: $error") }
                        }
                    },
                    enabled = onlineTilesEnabled,
                    source = rasterLayer.source,
                    percent = rasterLayer.transparencyPercent,
                    onEnabledChange = { enabled ->
                        scope.launch {
                            // An underlay is invisible under the shipped styles, and the sheet offers no way back from one.
                            if (enabled && rasterLayer.placement == RasterPlacement.Underlay) {
                                withContext(Dispatchers.IO) { container.setRasterPlacement(RasterPlacement.Overlay) }
                                    .onFailure { error -> Log.w(TAG, "online tiles placement not saved: $error") }
                            }
                            container.setOnlineTilesEnabled(enabled).onFailure { error ->
                                Log.w(TAG, "online tiles switch failed: $error")
                            }
                        }
                    },
                    onTransparencyChange = { percent, store ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                container.setRasterTransparency(percent, store)
                            }.onFailure { error ->
                                Log.w(TAG, "online tiles transparency not saved: $error")
                            }
                        }
                    },
                    onCustomSource = { template ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                container.useCustomRasterSource(template)
                            }.onFailure { error ->
                                Log.w(TAG, "custom tile source rejected: $error")
                                Toast.makeText(context, customTilesRejected, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                )
                if (favouritesLayerPluginOn) {
                    LayerSection(title = stringResource(FavouritesLayerStrings.string.favourites_layer_title)) {
                        LayerToggle(
                            label = stringResource(FavouritesLayerStrings.string.favourites_layer_icons),
                            checked = favouritesLayerSettings.iconsPerPoint,
                            onChange = { enabled ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { container.favouritesLayerSettings.setIconsPerPoint(enabled) }
                                        .onFailure { error -> Log.w(TAG, "saved-place icons not saved: $error") }
                                }
                            },
                        )
                        val shapes = favouriteShapeChoices()
                        LayerMarkerShapeOptions(
                            title = stringResource(FavouritesLayerStrings.string.favourites_layer_shape_title),
                            labels = shapes.map { choice -> markerShapeLabel(choice) },
                            selectedIndex = shapes.indexOf(favouritesLayerSettings.markerShape),
                            onSelect = { index ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { container.favouritesLayerSettings.setMarkerShape(shapes[index]) }
                                        .onFailure { error -> Log.w(TAG, "saved-place shape not saved: $error") }
                                }
                            },
                        )
                        LayerToggle(
                            label = stringResource(FavouritesLayerStrings.string.favourites_layer_names),
                            checked = favouritesLayerSettings.showNames,
                            onChange = { enabled ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { container.favouritesLayerSettings.setShowNames(enabled) }
                                        .onFailure { error -> Log.w(TAG, "saved-place names not saved: $error") }
                                }
                            },
                        )
                        if (favouriteGroups.isEmpty()) {
                            BasicText(
                                text = stringResource(FavouritesLayerStrings.string.favourites_layer_no_groups),
                                style = TextStyle(color = LocalShellColors.current.muted, fontSize = NO_GROUPS_FONT_SP.sp),
                            )
                        }
                        for (group in favouriteGroups) {
                            LayerToggle(
                                label = group,
                                checked = isGroupShown(favouritesLayerSettings, group),
                                onChange = { checked ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { container.favouritesLayerSettings.setGroupShown(group, checked) }
                                            .onFailure { error -> Log.w(TAG, "saved list visibility not saved: $error") }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        // Search covers the map while it picks a point for the plan.
        if (!navigationActive && plannerSheetShown && !searchExpanded) {
            RoutePlanPanel(
                state = shownPlan,
                topReserve = plannerReserve,
                strings = strings,
                recent = recentRoutes,
                turnIndex = turnIndex,
                parseCoordinate = container.coordinateParser,
                onStartPoint = { point, label ->
                    scope.launch { setPlanPoint(container, RoutePlanRole.Start, point, label) }
                },
                onDestinationPoint = { point, label ->
                    scope.launch { setPlanPoint(container, RoutePlanRole.Destination, point, label) }
                },
                onAddVia = { point, label -> addStop(RoutePlanPoint(point, label)) },
                // A stop is a new search; the words that found the destination would only be in the way.
                onSearch = {
                    clearSearch()
                    searchExpanded = true
                },
                onRemoveVia = { index ->
                    scope.launch {
                        invokePlannerCommand(
                            container,
                            RoutePlannerContract.removeVia,
                            buildJsonObject { put("index", index) },
                        )
                    }
                },
                onMoveVia = { from, to ->
                    scope.launch {
                        invokePlannerCommand(
                            container,
                            RoutePlannerContract.moveVia,
                            buildJsonObject {
                                put("from", from)
                                put("to", to)
                            },
                        )
                    }
                },
                onTurnChange = { index ->
                    turnIndex = index
                    turnRequest += 1
                },
                onReuse = { entry ->
                    scope.launch {
                        invokePlannerCommand(
                            container,
                            RoutePlannerContract.reuseHistory,
                            buildJsonObject { put("index", recentRoutes.indexOf(entry)) },
                        )
                    }
                },
                onUndo = {
                    scope.launch {
                        invokePlannerCommand(container, RoutePlannerContract.undo, JsonObject(emptyMap()))
                    }
                },
                onRedo = {
                    scope.launch {
                        invokePlannerCommand(container, RoutePlannerContract.redo, JsonObject(emptyMap()))
                    }
                },
                onSwap = {
                    scope.launch {
                        invokePlannerCommand(container, RoutePlannerContract.swap, JsonObject(emptyMap()))
                    }
                },
                onSelectAlternative = { index ->
                    scope.launch {
                        invokePlannerCommand(
                            container,
                            RoutePlannerContract.select,
                            buildJsonObject { put("index", index) },
                        )
                    }
                },
                modeIcon = { mode -> routeProfilePainter(mode) },
                // The planner follows the active profile, so the chip and the
                // map's own profile bar are one switch.
                onSelectMode = { mode -> container.activeProfile.activate(BuiltInProfiles.idOf(mode)) },
                onStart = planStart,
                onSave = planSave,
                onClose = closePlan,
                onApplyPreferences = { options ->
                    logRoutePreferences(plan.profile, overridden = true, options)
                    scope.launch {
                        invokePlannerCommand(
                            container,
                            RoutePlannerContract.setPreferences,
                            buildJsonObject {
                                put("hills", options.hills.serializedValue)
                                put("busy_roads", options.busyRoads.serializedValue)
                                put("rough_surfaces", options.roughSurfaces.serializedValue)
                                put("steps", options.steps.serializedValue)
                                put("trail_difficulty", options.trailDifficulty.serializedValue)
                            },
                        )
                    }
                },
                onResetPreferences = {
                    scope.launch {
                        invokePlannerCommand(container, RoutePlannerContract.resetPreferences, JsonObject(emptyMap()))
                    }
                },
                // The bare pack failure opens the same Map downloads screen
                // the Settings index row opens. It never calls the planner's
                // download command, which needs a region prompt it lacks.
                onOpenDownloads = {
                    DownloadsScreenSession.show()
                },
                onDownloadMissing = {
                    scope.launch {
                        invokePlannerCommand(container, RoutePlannerContract.downloadMissing, JsonObject(emptyMap()))
                    }
                },
                preferUkrainian = LocalConfiguration.current.locales[0].language == "uk",
                warnings = warningRows,
                chart = routeChart,
                rangeStats = { range -> elevationChartSelection(routeProfile, range) },
                onChartAxis = { axis -> chartAxis = axis },
                times = routePreviewTimes,
                alternativeAscentMeters = routeAscents,
                units = units,
                dark = dark,
                // The preview is the default view; the sheet's pinned bar
                // moves it to Stops, Details or Preferences and back.
                view = routeSheetView,
                onViewChange = { routeSheetView = it },
                warningsVisible = plannerWarningsVisible,
                onWarningsVisibleChange = { plannerWarningsVisible = it },
            )
        }
        val trackCardTrack = selectedTrack
        val trackCardSummary = selectedSummary
        if (!navigationActive && trackCardTrack != null) {
            BackHandler {
                selectedTrack = null
                selectedSummary = null
                selectedFolderName = null
            }
            TrackMapCardHost(
                card =
                    TrackMapCard(
                        id = trackCardTrack.id.value,
                        name = trackCardSummary?.name ?: trackCardTrack.name,
                        colour = trackCardSummary?.style?.colour ?: trackCardTrack.style.colour,
                        listName = selectedFolderName,
                        savedAtMillis = trackCardSummary?.savedAtMillis ?: 0L,
                        distanceMeters = trackCardTrack.analysis.distanceMeters,
                        ascentMeters = trackCardTrack.analysis.ascentMeters,
                        movingMillis = trackCardTrack.analysis.movingTimeMillis,
                        hidden = trackCardSummary?.hidden ?: trackCardTrack.hidden,
                        colours = TrackPalette.COLOURS,
                    ),
                strings = strings,
                units = units,
                onAction = { action ->
                    when (action) {
                        TrackMapCardAction.ANALYSIS -> {
                            TrackAnalysisSession.show(trackCardTrack)
                            selectedTrack = null
                            selectedSummary = null
                            selectedFolderName = null
                        }

                        TrackMapCardAction.VISIBILITY -> {
                            val hidden = !(trackCardSummary?.hidden ?: trackCardTrack.hidden)
                            scope.launch {
                                when (val outcome = container.tracks.setHidden(trackCardTrack.id, hidden)) {
                                    is Outcome.Success -> {
                                        selectedTrack = trackCardTrack.copy(hidden = hidden)
                                        selectedSummary = trackCardSummary?.copy(hidden = hidden)
                                    }

                                    is Outcome.Failure -> {
                                        Log.w(TAG, "track visibility not saved: ${outcome.error}")
                                    }
                                }
                            }
                        }
                    }
                },
                onColour = { colour ->
                    val style = (trackCardSummary?.style ?: trackCardTrack.style).copy(colour = colour)
                    scope.launch {
                        when (val outcome = container.tracks.setStyle(trackCardTrack.id, style)) {
                            is Outcome.Success -> {
                                selectedTrack = trackCardTrack.copy(style = style)
                                selectedSummary = trackCardSummary?.copy(style = style)
                            }

                            is Outcome.Failure -> {
                                Log.w(TAG, "track colour not saved: ${outcome.error}")
                            }
                        }
                    }
                },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .reportsBottomChrome(key = BOTTOM_SHEET_KEY),
            )
        }
        val relation = selectedRelation
        val relationSummaryNow = relationSummary
        if (!navigationActive && relation != null && relationSummaryNow != null) {
            BackHandler { selectedRelation = null }
            RelationAnalysisPanel(
                summary = relationSummaryNow,
                chart = relationChart,
                strings = strings,
                units = units,
                dark = dark,
                onClose = { selectedRelation = null },
            )
        }
        val analysisSummaryNow = analysisSummary
        if (!navigationActive && analysisTrack != null && analysisSummaryNow != null) {
            BackHandler { TrackAnalysisSession.hide() }
            TrackAnalysisPanel(
                summary = analysisSummaryNow,
                chart = analysisChart,
                strings = strings,
                units = units,
                dark = dark,
                onAxis = { axis -> analysisAxis = axis },
                onRange = { range -> analysisRange = range },
                onClose = { TrackAnalysisSession.hide() },
                onFollow = {
                    val track = analysisTrack
                    val plan = track?.followPlan(followPositionNow())
                    if (track == null || plan == null) {
                        Log.w(TAG, "track follow has no line")
                    } else {
                        followSheet = FollowTrackSheetState(track = track, plan = plan)
                    }
                },
            )
        }
        val openFollowSheet = followSheet
        if (!navigationActive && openFollowSheet != null) {
            BackHandler { followSheet = null }
            FollowTrackSheet(
                display =
                    followTrackSheetDisplay(
                        plan = openFollowSheet.plan,
                        name = openFollowSheet.track.name,
                        distanceMeters = openFollowSheet.track.analysis.distanceMeters,
                        ascentMeters = openFollowSheet.track.analysis.ascentMeters,
                        selected = openFollowSheet.selected,
                        strings = strings,
                        units = units,
                    ),
                dark = dark,
                onSelect = { start -> followSheet = openFollowSheet.copy(selected = start) },
                onStart = start@{
                    if (!isLocationOn(context)) {
                        locationOffNotice = LocationOffNotice(R.string.location_off_start_message)
                        return@start
                    }
                    scope.launch {
                        val route = openFollowSheet.track.followRoute(openFollowSheet.selected, followPositionNow())
                        if (route == null) {
                            Log.w(TAG, "track follow built no route")
                        } else {
                            when (val outcome = container.guidance.start(route, activeProfile.routeProfile, reroute = false)) {
                                is Outcome.Failure -> {
                                    Toast
                                        .makeText(context, guidanceStartFailureMessage(outcome.error), Toast.LENGTH_LONG)
                                        .show()
                                    Log.w(TAG, "track follow start failed: ${outcome.error}")
                                }

                                is Outcome.Success -> {
                                    navigationDestination = openFollowSheet.track.name?.takeIf { it.isNotBlank() }
                                    navigationVias = emptyList()
                                    navigationSheet = NavigationSheet.Collapsed
                                    followSheet = null
                                    TrackAnalysisSession.hide()
                                }
                            }
                        }
                    }
                },
                onClose = { followSheet = null },
            )
        }
        if (navigationActive) {
            NavigationOverlay(
                container = container,
                strings = strings,
                surface = surface,
                units = units,
                sheet = navigationSheet,
                destination = navigationDestination,
                vias = navigationVias,
                cameraPanned = cameraPanned,
                panSequence = panSequence,
                onCameraPanned = { panned -> cameraPanned = panned },
                onSheetChange = { sheet -> navigationSheet = sheet },
                onOpenAlerts = { alertsPageVisible = true },
                dark = dark,
            )
        }
        // Compose the index before its destinations so Back returns to it.
        if (settingsIndexVisible && !navigationActive) {
            BackHandler { SettingsIndexSession.hide() }
            SettingsIndexHost(
                content = settingsIndexPage,
                dark = dark,
                onBack = SettingsIndexSession::hide,
                onOpen = { target ->
                    when (target) {
                        SettingsIndexTarget.PROFILES -> ProfilesScreenSession.show()
                        SettingsIndexTarget.APPEARANCE -> ScreenSettingsSession.show()
                        SettingsIndexTarget.DOWNLOADS -> DownloadsScreenSession.show()
                        SettingsIndexTarget.SAVED -> FavouritesListsSession.show()
                        SettingsIndexTarget.TRACKS -> TrackLibraryScreen.show()
                        SettingsIndexTarget.ALERTS -> alertsPageVisible = true
                        SettingsIndexTarget.PLUGINS -> PluginManagerScreenSession.show()
                        SettingsIndexTarget.BACKUP -> BackupScreenSession.show()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (alertsPageVisible) {
            BackHandler { alertsPageVisible = false }
            AlertsScreenHost(
                state =
                    alertsPageState(
                        profile = container.alertSettings.activeProfile(),
                        settings = alertProfile.settings,
                        channels = alertProfile.channels,
                        poiKinds = alertProfile.poiKinds,
                        strings = strings,
                    ),
                strings = strings,
                dark = dark,
                onBack = { alertsPageVisible = false },
                onDone = { alertsPageVisible = false },
                onSwitch = { switch, enabled -> container.alerts.setEnabled(switch.toAlertKind(), enabled) },
                onChannel = { channel, enabled -> container.alerts.setChannel(channel.toAlertChannel(), enabled) },
                onPlaceKind = { kind, enabled ->
                    val current = container.alertSettings.current()
                    val kinds = if (enabled) current.poiKinds + kind else current.poiKinds - kind
                    container.alertSettings.setActive(
                        current.copy(
                            settings = current.settings.with(AlertKind.Poi, kinds.isNotEmpty()),
                            channels = if (enabled) current.channels.orBanner() else current.channels,
                            poiKinds = kinds,
                        ),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (listsVisible && !navigationActive && !widgetsSavedSheetOpen) {
            BackHandler { FavouritesListsSession.hide() }
            MapSavedListsHost(
                container = container,
                context = context,
                strings = strings,
                scope = scope,
                surface = surface,
                hiddenGroups = favouritesLayerSettings.hiddenGroups,
                origin = lastFix?.position,
                units = units,
                onClose = { FavouritesListsSession.hide() },
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The chevron's sheet (round 9 `k-half`). The map bar stays in view at
        // its foot with the chevron turned down, so the bar never jumps.
        if (widgetsSavedSheetOpen && !navigationActive) {
            val closeSheet = { widgetsSavedSheetOpen = false }
            WidgetsSavedSheetHost(
                container = container,
                strings = strings,
                units = units,
                origin = lastFix?.position,
                hiddenGroups = favouritesLayerSettings.hiddenGroups,
                actions =
                    WidgetsSavedSheetActions(
                        onEditWidgets = {
                            closeSheet()
                            layoutSheet = LayoutSheetOpen(MapLayoutTab.Widgets, fromHalfSheet = true)
                        },
                        onOpenAllSaved = {
                            closeSheet()
                            FavouritesListsSession.show()
                        },
                        onOpenTile = { tile ->
                            closeSheet()
                            openSavedTile(tile.target)
                        },
                        onOpenSettings = {
                            closeSheet()
                            SettingsIndexSession.show()
                        },
                        onDismiss = closeSheet,
                    ),
            ) {
                MapBottomBar(
                    chromeKey = SHEET_BAR_KEY,
                    searchLabel = stringResource(ShellStrings.string.search_title),
                    searchText = stringResource(ShellStrings.string.map_bar_search),
                    sheetLabel = stringResource(ShellStrings.string.map_sheet_close),
                    active = profile,
                    onOpenSearch = {
                        closeSheet()
                        searchExpanded = true
                    },
                    onSelectProfile = container.activeProfile::activate,
                    onOpenAllProfiles = {
                        closeSheet()
                        ProfilesScreenSession.show()
                    },
                    onOpenSheet = closeSheet,
                    inSheet = true,
                    modifier = Modifier.offset(y = PROFILE_SWITCH_DROP_DP.dp),
                )
            }
        }
        if (libraryVisible && !navigationActive) {
            BackHandler { TrackLibraryScreen.hide() }
            // Android knows no type for GPX, so the picker offers every file and
            // the import itself refuses one that is not a track.
            val pickTrack =
                rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        scope.launch { container.trackShare.prepare(uri.toString(), ContentResolverSharedReader(context)) }
                    }
                }
            val libraryFlow =
                remember(container) {
                    container.streamAccess.subscribe<TrackLibraryState>(TrackLibraryContract.stateStream)
                }
            val libraryState by libraryFlow.collectAsState(initial = TrackLibraryState())
            TrackLibraryHost(
                state = libraryState,
                strings = strings,
                dark = dark,
                onClose = { TrackLibraryScreen.hide() },
                onOpenTrack = { trackId ->
                    scope.launch {
                        when (val outcome = container.tracks.stored(TrackId(trackId))) {
                            is Outcome.Success -> TrackAnalysisSession.show(outcome.value)
                            is Outcome.Failure -> Log.w(TAG, "library track not loaded: ${outcome.error}")
                        }
                    }
                },
                onImport = { pickTrack.launch(arrayOf("*/*")) },
                onCreateFolder = { name ->
                    scope.launch {
                        invokeTrackLibraryCommand(container, context, TrackLibraryContract.createFolder, listParams("name" to name))
                    }
                },
                onRenameFolder = { folderId, name ->
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.renameFolder,
                            listParams("folderId" to folderId, "name" to name),
                        )
                    }
                },
                onEditTrack = { trackId, name, description, folderId, hidden ->
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.editTrack,
                            buildJsonObject {
                                put("trackId", trackId)
                                put("name", name)
                                put("description", description)
                                put("folderId", folderId.orEmpty())
                                put("hidden", hidden)
                            },
                        )
                    }
                },
                onMoveTrack = { trackId, folderId ->
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.moveTrack,
                            listParams("trackId" to trackId, "folderId" to folderId.orEmpty()),
                        )
                    }
                },
                onDeleteTrack = { trackId ->
                    scope.launch {
                        invokeTrackLibraryCommand(container, context, TrackLibraryContract.deleteTrack, listParams("trackId" to trackId))
                    }
                },
                onShare = { trackId ->
                    scope.launch {
                        when (val file = container.trackExport.fileFor(TrackId(trackId))) {
                            is Outcome.Failure -> {
                                Log.w(TAG, "track share failed: ${file.error}")
                            }

                            is Outcome.Success -> {
                                container.trackExport.share(file.value).onFailure { error ->
                                    Log.w(TAG, "track share rejected: $error")
                                }
                            }
                        }
                    }
                },
                onSave = { trackId ->
                    scope.launch {
                        when (val result = saveTrack(container.trackExport, TrackId(trackId))) {
                            TrackSaveResult.Saved -> {
                                Toast
                                    .makeText(context, strings.resolve(TRACK_EXPORT_SAVED_KEY), Toast.LENGTH_SHORT)
                                    .show()
                            }

                            // A dismissed picker is an answer, so it shows nothing.
                            TrackSaveResult.Cancelled -> {
                                Unit
                            }

                            is TrackSaveResult.Failed -> {
                                Log.w(TAG, "track save failed: ${result.error}")
                                Toast
                                    .makeText(
                                        context,
                                        strings.resolve(TRACK_EXPORT_FAILED_KEY, listOf(result.error.toString())),
                                        Toast.LENGTH_LONG,
                                    ).show()
                            }
                        }
                    }
                },
                onOpenLink = { uri ->
                    container.platformActions.openUri(uri).onFailure { error ->
                        Log.w(TAG, "track description link rejected: $error")
                    }
                },
                onUndo = {
                    scope.launch {
                        invokeTrackLibraryCommand(container, context, TrackLibraryContract.undo, JsonObject(emptyMap()))
                    }
                },
                onQueryChange = { query ->
                    libraryQuerySequence[0] += 1
                    val sequence = libraryQuerySequence[0]
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.setQuery,
                            listParams("query" to query, "sequence" to sequence.toString()),
                        )
                    }
                },
                onSortChange = { sort: TrackSort ->
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.setSort,
                            listParams(
                                "sort" to sort.wireName,
                                "latitude" to cameraNow().center.latitude.toString(),
                                "longitude" to cameraNow().center.longitude.toString(),
                            ),
                        )
                    }
                },
                onSelectFolder = { folderId ->
                    scope.launch {
                        invokeTrackLibraryCommand(
                            container,
                            context,
                            TrackLibraryContract.selectFolder,
                            listParams("folderId" to folderId.orEmpty()),
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            TrackShareNotice(
                container = container,
                strings = strings,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = NO_MAP_PADDING_DP.dp, end = NO_MAP_PADDING_DP.dp, bottom = LIBRARY_NOTICE_BOTTOM_DP.dp),
            )
        }
        if (!navigationActive) {
            ProfilesScreenHost(container)
        }
        if (settingsVisible && !navigationActive) {
            BackHandler { ScreenSettingsSession.hide() }
            val sunSummary =
                remember(sunTimes) {
                    sunTimes?.let {
                        DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(it.sunset)
                    }
                }
            val profiles by remember(container) {
                container.streamAccess.subscribe<ProfilesState>(ProfilesUiContract.stateStream)
            }.collectAsState(initial = ProfilesState())
            val profileName = profileDisplayName(profile, profiles, strings)
            val pageState =
                remember(screenSettings, systemDark, sunSummary, profileName) {
                    ScreenSettingsPageState(
                        values = screenSettings,
                        systemDark = systemDark,
                        profileLabel = profileName,
                        sunSummary = sunSummary,
                    )
                }
            ScreenSettingsHost(
                content = screenSettingsContent(pageState, strings),
                dark = dark,
                onBack = { ScreenSettingsSession.hide() },
                onChoice = { key, index ->
                    scope.launch(Dispatchers.IO) {
                        when (key) {
                            SCREEN_ROW_APP_THEME -> {
                                container.screenSettings.set(ScreenSettings.APP_THEME_KEY, AppThemeChoice.entries[index].wire)
                            }

                            SCREEN_ROW_LANGUAGE -> {
                                container.screenSettings.set(ScreenSettings.LANGUAGE_KEY, UiLanguage.entries[index].wire)
                            }
                        }
                    }
                },
                onSwitch = { key, checked ->
                    scope.launch(Dispatchers.IO) {
                        when (key) {
                            SCREEN_ROW_NIGHT_FOLLOW -> {
                                container.screenSettings.set(
                                    ScreenSettings.NIGHT_MAP_KEY,
                                    if (checked) NightMapMode.FOLLOW_SYSTEM.wire else NightMapMode.BY_SUN.wire,
                                )
                            }

                            SCREEN_ROW_NIGHT_SUN -> {
                                container.screenSettings.set(
                                    ScreenSettings.NIGHT_MAP_KEY,
                                    if (checked) NightMapMode.BY_SUN.wire else NightMapMode.FOLLOW_SYSTEM.wire,
                                )
                            }

                            SCREEN_ROW_KEEP_SCREEN_ON -> {
                                container.screenSettings.set(ScreenSettings.KEEP_SCREEN_ON_KEY, checked.toString())
                            }

                            SCREEN_ROW_DISABLE_ANIMATIONS -> {
                                container.screenSettings.set(ScreenSettings.ANIMATIONS_KEY, (!checked).toString())
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (backupVisible && !navigationActive) {
            BackupScreenHost(container)
        }
        if (managerVisible && !navigationActive) {
            BackHandler { PluginManagerScreenSession.hide() }
            PluginManagerScreen(
                statuses = pluginStatuses,
                resolve = { key -> strings.resolve(key) },
                onSetEnabled = { id, enabled ->
                    scope.launch { setPluginEnabled(container, id, enabled) }
                },
                onClose = PluginManagerScreenSession::hide,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (downloadsVisible && !navigationActive) {
            val downloadsFlow =
                remember(container) {
                    container.streamAccess.subscribe<DownloadsState>(DownloadsUiContract.stateStream)
                }
            val downloadsState by downloadsFlow.collectAsState(initial = DownloadsState())
            var downloadSettingsOpen by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { MapChromeSession.tokenForm.collect { downloadSettingsOpen = it } }
            LaunchedEffect(Unit) { invokeDownloadsCommand(container, DownloadsUiContract.open, JsonObject(emptyMap())) }
            val closeSheet: () -> Unit = {
                scope.launch {
                    invokeDownloadsCommand(container, DownloadsUiContract.selectRegion, listParams("region" to ""))
                }
            }
            val closeDownloads = {
                closeSheet()
                DownloadsScreenSession.hide()
            }
            // System back leaves the settings sheet, then the sheet, then the
            // screen. Without this the screen is a dead end: it covers the map
            // and the only other control that closes it is the header's chevron.
            BackHandler {
                when {
                    downloadSettingsOpen -> downloadSettingsOpen = false
                    downloadsState.selected != null -> closeSheet()
                    else -> closeDownloads()
                }
            }
            val freeBytes by produceState<Long?>(null, downloadsState.installedRows) {
                value = withContext(Dispatchers.IO) { usableSpaceOf(context.filesDir) }
            }
            DownloadsScreenContent(
                state = downloadsState,
                preferUkrainian = LocalConfiguration.current.locales[0].language == "uk",
                showSettings = downloadSettingsOpen,
                freeBytes = freeBytes,
                onClose = closeDownloads,
                onOpenRegion = { region ->
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.selectRegion, listParams("region" to region))
                    }
                },
                onCloseSheet = closeSheet,
                onDownload = { region ->
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.downloadRegion, listParams("region" to region))
                    }
                },
                onCancel = { region ->
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.cancelRegion, listParams("region" to region))
                    }
                },
                onRemove = { region ->
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.removeRegion, listParams("region" to region))
                    }
                },
                onSearch = { query ->
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.search, listParams("query" to query))
                    }
                },
                onUpdateAll = {
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.updateAll, JsonObject(emptyMap()))
                    }
                },
                onSaveServer = { url, token ->
                    downloadSettingsOpen = false
                    scope.launch {
                        invokeDownloadsCommand(
                            container,
                            DownloadsUiContract.setServer,
                            buildJsonObject {
                                put("url", url)
                                put("token", token)
                            },
                        )
                    }
                },
                onToggleSettings = { downloadSettingsOpen = !downloadSettingsOpen },
                modifier = Modifier.fillMaxSize(),
                onSetMobileData = { wifiOnlyToAny ->
                    scope.launch {
                        invokeDownloadsCommand(
                            container,
                            DownloadsUiContract.setMobileData,
                            listParams("policy" to if (wifiOnlyToAny) "any" else "wifi_only"),
                        )
                    }
                },
                onUseMobileDataNow = {
                    scope.launch {
                        invokeDownloadsCommand(container, DownloadsUiContract.useMobileDataNow, JsonObject(emptyMap()))
                    }
                },
                onSetAutoUpdate = { enabled ->
                    scope.launch {
                        invokeDownloadsCommand(
                            container,
                            DownloadsUiContract.setAutoUpdate,
                            listParams("enabled" to enabled.toString()),
                        )
                    }
                },
                onSetDownloadsEnabled = { enabled ->
                    scope.launch {
                        invokeDownloadsCommand(
                            container,
                            DownloadsUiContract.setDownloadsEnabled,
                            listParams("enabled" to enabled.toString()),
                        )
                    }
                },
            )
        }
        val shareConfirmation = trackShareConfirmation
        if (shareConfirmation != null) {
            BackHandler { container.trackShare.cancel() }
            val confirmContent =
                remember(shareConfirmation, strings) {
                    trackImportConfirmContent(
                        fileName = shareConfirmation.fileName,
                        trackCount = shareConfirmation.trackCount,
                        strings = strings,
                    )
                }
            TrackImportConfirmSheet(
                content = confirmContent,
                onImport = { scope.launch { container.trackShare.confirm() } },
                onCancel = { container.trackShare.cancel() },
            )
        }
        locationOffNotice?.takeIf { !permissionNotice }?.let { notice ->
            LocationNotice(
                colors = windowColors,
                title = stringResource(R.string.location_off_title),
                message = stringResource(notice.message),
                onOpenSettings = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    } catch (error: ActivityNotFoundException) {
                        Log.w(TAG, "location settings unavailable: ${error.javaClass.simpleName}")
                    }
                    locationOffNotice = null
                },
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        if (permissionNotice) {
            LocationNotice(
                colors = windowColors,
                title = stringResource(R.string.nav_permission_notice_title),
                message = stringResource(R.string.nav_permission_required_message),
                onOpenSettings = {
                    val intent =
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse(permissionSettingsData(context.packageName)))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(intent)
                    } catch (error: ActivityNotFoundException) {
                        Log.w(TAG, "permission settings unavailable: ${error.javaClass.simpleName}")
                    }
                    permissionNotice = false
                },
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
    LaunchedEffect(surface.host, bundle) {
        launch(start = CoroutineStart.UNDISPATCHED) { harness.run(surface, bundle) }
    }
    LaunchedEffect(surface.host, activeStyle) {
        surface.host.setStyle(activeStyle).onFailure { error ->
            Log.w(TAG, "style rejected: $error")
        }
        surface.host.applyStyleDiff(StyleDiff(activeStyle.id, activeLayers)).onFailure { error ->
            Log.w(TAG, "style layers rejected: $error")
        }
        Log.i(
            TAG,
            "map-ready region=${bundle.sources.regionName} contours=${bundle.sources.hasContours} " +
                "style=${activeStyle.id.value}",
        )
    }
    LaunchedEffect(surface.host, activeStyle.id, contoursEnabled) {
        // The synthetic DataSource publishes a contour-index line from the same
        // archive as the overlay, so the "Contours" switch owns it too. Install
        // it first so the overlay's index line stays above the seam.
        when (val installed = installDataSourceLayer(container.dataSources, surface.host, contoursEnabled)) {
            is Outcome.Success -> {
                Log.i(TAG, "data source layer ready owner=${container.dataSources.pluginId} enabled=$contoursEnabled")
            }

            is Outcome.Failure -> {
                Log.w(TAG, "data source layer not applied: ${installed.error}")
            }
        }
        when (val contours = container.contours.apply(surface.host, activeStyle.id, contoursEnabled)) {
            is Outcome.Success -> Log.i(TAG, "contour layers ready enabled=$contoursEnabled")
            is Outcome.Failure -> Log.w(TAG, "contour layers not applied: ${contours.error}")
        }
    }
    LaunchedEffect(surface.host, activeStyle.id, onlineTilesEnabled, rasterLayer, rasterAreaPacks) {
        when (
            val installed =
                container.rasterTiles.apply(
                    host = surface.host,
                    styleId = activeStyle.id,
                    enabled = onlineTilesEnabled,
                    layer = rasterLayer,
                    areas = container.rasterAreas.layers(),
                )
        ) {
            is Outcome.Success -> {
                Log.i(
                    TAG,
                    "online tiles ready enabled=$onlineTilesEnabled source=${rasterLayer.source.displayName} " +
                        "placement=${rasterLayer.placement} percent=${rasterLayer.transparencyPercent}",
                )
            }

            is Outcome.Failure -> {
                Log.w(TAG, "online tiles not applied: ${installed.error}")
            }
        }
    }
}

/** The glyph of [profile], the same one the map's profile bar shows. */
@Composable
private fun routeProfilePainter(profile: RouteProfile): Painter =
    painterResource(
        when (profile) {
            RouteProfile.Bike -> ProfileIcons.drawable.ic_profile_bike
            RouteProfile.Hike -> ProfileIcons.drawable.ic_profile_hike
            RouteProfile.Walk, RouteProfile.Car -> ProfileIcons.drawable.ic_profile_walk
        },
    )

/** The opened place's pin. It collects the camera itself, so a camera frame redraws only the pin. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapPlacePin(
    surface: MapSurface,
    card: PlaceCard,
    viewport: IntSize,
    anchorOffset: ScreenOffset,
) {
    val camera by surface.host.camera.collectAsState()
    PlacePin(card = card, camera = camera, viewport = viewport, anchorOffset = anchorOffset)
}

/** The title of a card with neither a name nor a category. */
private const val POINT_TITLE_KEY = "place_card_point"
private const val PLACE_COPIED_KEY = "place_card_copied"
private const val PLACE_ACTION_FAILED_KEY = "place_card_action_failed"

private suspend fun centerOnSaved(
    surface: MapSurface,
    point: GeoPoint,
    zoom: Double? = null,
) {
    surface.host
        .animateCamera(CameraUpdate(center = point, zoom = zoom))
        .onFailure { error -> Log.w(TAG, "show saved item on map failed: $error") }
}

/** Frames [points], or centers a single one. Following stops first, so the next fix does not pull the map back. */
private suspend fun showPointsOnMap(
    container: AppContainer,
    surface: MapSurface,
    points: List<GeoPoint>,
) {
    val bounds = boundsOf(points) ?: return
    container.cameraModes.free().onFailure { error -> Log.w(TAG, "following not stopped: $error") }
    if (bounds.southWest == bounds.northEast) {
        centerOnSaved(surface, bounds.southWest)
    } else {
        surface.host.fitBounds(bounds.clearOfControls()).onFailure { error -> Log.w(TAG, "saved places not fitted: $error") }
    }
}

/**
 * Whether [context]'s activity is being destroyed for a configuration change.
 * The composition context is a localized wrapper, so unwrap to the activity.
 */
private fun isChangingConfigurations(context: Context): Boolean {
    var current: Context? = context
    while (current != null) {
        if (current is Activity) {
            return current.isChangingConfigurations
        }
        current = (current as? ContextWrapper)?.baseContext
    }
    return false
}

/** The full Saved screen over the map, with its commands and the persisted visibility store. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapSavedListsHost(
    container: AppContainer,
    context: Context,
    strings: Strings,
    scope: CoroutineScope,
    surface: MapSurface,
    hiddenGroups: Set<String>,
    origin: GeoPoint?,
    units: UnitSystem,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listsFlow =
        remember(container) {
            container.streamAccess.subscribe<FavouriteListsState>(FavouritesUiContract.listsStream)
        }
    val listsState by listsFlow.collectAsState(initial = FavouriteListsState())
    // Every way out of the screen ends this composition: back, the chevron,
    // Show on map, Tracks and a navigation start. A recreation (a system font
    // size change relaunches the activity) ends it too, but the screen reopens
    // with its filter typed: skipping the clear then keeps the plugin's query
    // and the restored field in agreement.
    DisposableEffect(container) {
        onDispose {
            if (!isChangingConfigurations(context)) {
                container.savedSearch.clear()
            }
        }
    }
    FavouritesListsHost(
        state = listsState,
        strings = strings,
        hiddenGroups = hiddenGroups,
        onCreateList = { name, color ->
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.createList, listParams("name" to name, "color" to color))
            }
        },
        onMovePoint = { pointId, list ->
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.movePoint, listParams("pointId" to pointId, "list" to list))
            }
        },
        onRecolourList = { list, color ->
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.recolourList, listParams("list" to list, "color" to color))
            }
        },
        onSetSpecial = { pointId, special ->
            val command =
                when (special) {
                    FavouriteSpecial.HOME -> FavouritesUiContract.setHome
                    FavouriteSpecial.WORK -> FavouritesUiContract.setWork
                }
            scope.launch {
                invokeListsCommand(container, command, listParams("pointId" to pointId))
            }
        },
        onDeletePoint = { pointId ->
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.deletePoint, listParams("pointId" to pointId)) {
                    Toast.makeText(context, strings.resolve(PLACE_DELETE_FAILED_KEY), Toast.LENGTH_LONG).show()
                }
            }
        },
        onRenamePoint = { pointId, name, onResult ->
            scope.launch {
                when (val outcome = container.commandBus.invoke(FavouriteCommandIds.RENAME, listParams("id" to pointId, "name" to name))) {
                    is Outcome.Success -> {
                        onResult(null)
                    }

                    is Outcome.Failure -> {
                        Log.w(TAG, "lists command ${FavouriteCommandIds.RENAME} failed: ${outcome.error}")
                        // A duplicate stays in the panel with its own message; the
                        // toast would only repeat that the rename failed.
                        if (outcome.error != AppError.Duplicate) {
                            Toast.makeText(context, strings.resolve(PLACE_RENAME_FAILED_KEY), Toast.LENGTH_LONG).show()
                        }
                        onResult(outcome.error)
                    }
                }
            }
        },
        onUndo = {
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.undo, JsonObject(emptyMap())) {
                    Toast.makeText(context, strings.resolve(LISTS_UNDO_FAILED_KEY), Toast.LENGTH_LONG).show()
                }
            }
        },
        onQueryChange = container.savedSearch::filter,
        onSortChange = { sort ->
            scope.launch {
                invokeListsCommand(container, FavouritesUiContract.setSort, listParams("sort" to sort.wireName))
            }
        },
        onClose = onClose,
        onToggleGroupShown = { group, shown ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    container.favouritesLayerSettings.setGroupShown(group, shown)
                }.onFailure { error ->
                    Log.w(TAG, "saved list visibility not saved: $error")
                }
            }
        },
        onShowOnMap = { place ->
            scope.launch { container.showSavedPlaceCard(place) }
        },
        onShowAllOnMap = { points -> scope.launch { showPointsOnMap(container, surface, points) } },
        origin = origin,
        units = units,
        onOpenTracks = {
            onClose()
            TrackLibraryScreen.show()
        },
        modifier = modifier,
    )
}

/**
 * The approved round-9 bottom bar in one chrome: Search, a divider, the three
 * pinned profile dots with the grid button, and the chevron at the right end.
 * The bar reports one bottom-chrome reach, so the credit, Layers, the scale bar
 * and the banners all read a single owner. [onSelectProfile] keeps the train 90
 * fix: each dot selects its own profile rather than cycling to the next one.
 * Search has a bounded slot and the profile cluster takes the remaining width,
 * so the fixed-width chevron is never squeezed off the right end. [inSheet]
 * draws the same bar at the foot of the chevron's sheet (round 9 `k-half`):
 * filled with the soft surface, without the floating ring, and with the
 * chevron turned down to close the sheet.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapBottomBar(
    chromeKey: Any,
    searchLabel: String,
    searchText: String,
    sheetLabel: String,
    active: ProfileId,
    onOpenSearch: () -> Unit,
    onSelectProfile: (ProfileId) -> Unit,
    onOpenAllProfiles: () -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
    inSheet: Boolean = false,
) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape((MAP_BOTTOM_BAR_HEIGHT_DP / 2).dp)
    val fill = if (inSheet) colors.soft else colors.glass
    val searchSlot = searchSlotWidthDp(LocalConfiguration.current.screenWidthDp)
    Row(
        modifier =
            modifier
                .height(MAP_BOTTOM_BAR_HEIGHT_DP.dp)
                .then(if (inSheet) Modifier else Modifier.floatingSurface(colors, shape))
                .background(fill, shape)
                .padding(horizontal = BAR_INSET_DP.dp)
                .reportsBottomChrome(key = chromeKey),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Search is the first child. Its 48 dp target matches every other
        // control in the bar, and the label is both drawn and spoken. The slot
        // is bounded so the label cannot push the chevron off the bar.
        Row(
            modifier =
                Modifier
                    .heightIn(min = SEARCH_COLLAPSED_MIN_HEIGHT_DP.dp)
                    .width(searchSlot.dp)
                    .clickable(role = Role.Button, onClick = onOpenSearch)
                    .semantics { contentDescription = searchLabel },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (searchSlot > SHEET_CHEVRON_TARGET_DP) Arrangement.Start else Arrangement.Center,
        ) {
            ShellIcon(ShellIcons.Search, colors.ink, Modifier.size(SHEET_CHEVRON_GLYPH_DP.dp))
            // The bounded slot cut "Search places" to "Search …" at every font
            // scale. The short label shows, the full one is spoken, and the word
            // shrinks to its slot instead of being cut at a large font scale.
            if (searchSlot > SHEET_CHEVRON_TARGET_DP) {
                FittedLabel(
                    text = searchText,
                    style = TextStyle(color = colors.ink, fontSize = BAR_SEARCH_FONT_SP.sp),
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(start = BAR_SEARCH_GAP_DP.dp)
                            .clearAndSetSemantics {},
                )
            }
        }
        // Divider between the search field and the profile cluster.
        Spacer(
            Modifier
                .size(DIVIDER_WIDTH_DP.dp, DIVIDER_HEIGHT_DP.dp)
                .background(colors.line)
                .clearAndSetSemantics {},
        )
        ProfileSwitchBar(
            active = active,
            onSelect = onSelectProfile,
            onOpenAll = onOpenAllProfiles,
            modifier = Modifier.weight(1f, fill = false),
            barColor = fill,
        )
        Spacer(Modifier.width(BAR_SLOT_GAP_DP.dp))
        BottomBarChevron(
            label = sheetLabel,
            open = inSheet,
            onClick = onOpenSheet,
        )
    }
}

/**
 * The width of the bar's search control on a screen of [screenWidthDp]. The
 * other controls keep their 48 dp targets, so search gives up what is missing.
 */
internal fun searchSlotWidthDp(screenWidthDp: Int): Int =
    (BAR_SEARCH_WIDTH_DP - (BAR_FULL_SCREEN_WIDTH_DP - screenWidthDp).coerceAtLeast(0))
        .takeIf { it >= BAR_SEARCH_LABEL_MIN_WIDTH_DP } ?: SHEET_CHEVRON_TARGET_DP

/** The chevron at the right end of the map's bottom bar. It opens the widgets
 * and Saved sheet, and points down to close it while the sheet is [open]. The
 * drawn glyph is decoration; [label] is its spoken name.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun BottomBarChevron(
    label: String,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            modifier
                .size(SHEET_CHEVRON_TARGET_DP.dp)
                .clip(CircleShape)
                .background(colors.soft)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(if (open) ShellIcons.ChevronDown else ShellIcons.ChevronUp, colors.ink, Modifier.size(SHEET_CHEVRON_GLYPH_DP.dp))
    }
}

/** The search results' pins. This leaf reads the camera, so a pan re-runs the pins alone. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchPins(
    surface: MapSurface,
    state: SearchScreenState,
    viewport: IntSize,
    anchorOffset: ScreenOffset,
    openedPlace: GeoPoint?,
    strings: Strings,
    onSelect: (String) -> Unit,
) {
    val camera by surface.host.camera.collectAsState()
    SearchResultPins(
        hits = state.hits,
        camera = camera,
        viewport = viewport,
        anchorOffset = anchorOffset,
        openedPlace = openedPlace,
        strings = strings,
        onSelect = onSelect,
    )
}

/**
 * The search field and its result markers. The markers are projected from the
 * map's own camera, so this leaf is the one place that collects it: a pan
 * re-runs the markers, not the map content behind them. It is composed after a
 * collapse too, so the markers stay on the map until the results change.
 */
@Composable
private fun MapStyleChoice.layerStyleRow(active: MapStyleChoice): LayerStyleRow {
    val (name, hint) =
        when (this) {
            MapStyleChoice.MEADOW -> LayersStrings.string.layers_panel_style_meadow to LayersStrings.string.layers_panel_style_meadow_hint
            MapStyleChoice.TRAIL -> LayersStrings.string.layers_panel_style_trail to LayersStrings.string.layers_panel_style_trail_hint
        }
    return LayerStyleRow(stringResource(name), stringResource(hint), swatch(), selected = this == active)
}

@Composable
private fun markerShapeLabel(choice: MarkerShape?): String =
    stringResource(
        when (choice) {
            null -> FavouritesLayerStrings.string.favourites_layer_shape_stored
            MarkerShape.Circle -> FavouritesLayerStrings.string.favourites_layer_shape_circle
            MarkerShape.Square -> FavouritesLayerStrings.string.favourites_layer_shape_square
            MarkerShape.Octagon -> FavouritesLayerStrings.string.favourites_layer_shape_octagon
        },
    )

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchOverlay(
    surface: MapSurface,
    state: SearchScreenState,
    expanded: Boolean,
    showCollapsedField: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelect: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onlineSearchEnabled: Boolean,
    positionAllowed: Boolean,
    strings: Strings,
    resetKey: Int,
    openStates: Map<String, SearchOpenState>,
    openNow: Boolean,
    onOpenNowChange: (Boolean) -> Unit,
    distanceOrigin: GeoPoint?,
    recentSearches: List<String>,
    onClearRecent: () -> Unit,
    onEnableOnlineSearch: () -> Unit,
    onDisableOnlineSearch: () -> Unit,
    onAllowPosition: (Boolean) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    // The camera places hit markers and orders hits by distance. With no hits
    // it draws nothing, so the overlay that stays composed over the plain map
    // does not recompose on every pan frame.
    val unmarked = state.hits.isEmpty()
    val resting = remember(surface, unmarked) { surface.host.camera.value }
    val camera =
        if (unmarked) {
            resting
        } else {
            surface.host.camera
                .collectAsState()
                .value
        }
    val scope = rememberCoroutineScope()
    SearchScreenHost(
        hits = state.hits,
        expanded = expanded,
        showCollapsedField = showCollapsedField,
        onExpandedChange = onExpandedChange,
        loading = state.status == SearchScreenStatus.LOADING,
        failed = state.status == SearchScreenStatus.FAILED,
        camera = camera,
        onQueryChange = onQueryChange,
        onSelect = onSelect,
        onSubmit = onSubmit,
        onPick = onPick,
        onClear = onClear,
        onShowOnMap = {
            // All hits already draw as markers, so the card gives way to them.
            onExpandedChange(false)
            boundsOf(state.hits.map { it.position })?.let { bounds ->
                scope.launch {
                    val moved =
                        if (state.hits.size == 1) {
                            surface.host.animateCamera(CameraUpdate(center = bounds.southWest))
                        } else {
                            surface.host.fitBounds(bounds.clearOfControls())
                        }
                    moved.onFailure { error -> Log.w(TAG, "show results on map failed: $error") }
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
        // The host anchors the open card in the bottom thumb area and pads it
        // clear of the keyboard. The closed field belongs to the single bottom
        // bar, so the host suppresses its own collapsed pill.
        cardModifier =
            Modifier
                .navigationBarsPadding()
                .padding(BAR_PADDING_DP.dp),
        onlineSearchEnabled = onlineSearchEnabled,
        positionAllowed = positionAllowed,
        strings = strings,
        resetKey = resetKey,
        openStates = openStates,
        openNow = openNow,
        onOpenNowChange = onOpenNowChange,
        distanceOrigin = distanceOrigin,
        resultLimit = SearchScreenSession.DEFAULT_LIMIT,
        recentSearches = recentSearches,
        onClearRecent = onClearRecent,
        onEnableOnlineSearch = onEnableOnlineSearch,
        onDisableOnlineSearch = onDisableOnlineSearch,
        onAllowPosition = onAllowPosition,
        onlineStopped = state.onlineStopped != null,
        onOpenDownloads = onOpenDownloads,
    )
}

/**
 * The navigation screen. The engine publishes a state on every fix, so this
 * leaf collects that state and builds the screen from it: a fix re-runs the
 * screen alone, not the map content behind it.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun NavigationOverlay(
    container: AppContainer,
    strings: Strings,
    surface: MapSurface,
    units: UnitSystem,
    sheet: NavigationSheet,
    destination: String?,
    vias: List<String>,
    cameraPanned: Boolean,
    panSequence: Int,
    onCameraPanned: (Boolean) -> Unit,
    onSheetChange: (NavigationSheet) -> Unit,
    onOpenAlerts: () -> Unit,
    dark: Boolean,
) {
    val scope = rememberCoroutineScope()
    val navigationState by container.navigation.state.collectAsState()
    val fixture by container.navigationScreenFixture.state.collectAsState()
    val active = fixture?.state ?: navigationState
    val navigationCamera = container.navigationCamera
    val cameraSettings by navigationCamera.settings.collectAsState()
    val alertSettings =
        container.alertSettings.active
            .collectAsState()
            .value.settings
    val navigationAlerts by
        produceState(initialValue = NavigationAlertState()) {
            container.navigationAlertBanners.state.collect { value = it }
        }
    LaunchedEffect(container) {
        while (true) {
            delay(BANNER_TICK_MILLIS)
            container.navigationAlertBanners.onTick()
        }
    }
    val speedCurrentFlow =
        remember(container) {
            container.streamAccess.subscribe<SpeedWidgetValue>(InfoWidgetsContract.speedCurrentStream)
        }
    val speedAverageFlow =
        remember(container) {
            container.streamAccess.subscribe<SpeedWidgetValue>(InfoWidgetsContract.speedAverageStream)
        }
    val speedMaxFlow =
        remember(container) {
            container.streamAccess.subscribe<SpeedWidgetValue>(InfoWidgetsContract.speedMaxStream)
        }
    val speedCurrent by
        produceState(initialValue = SpeedWidgetValue(null)) {
            speedCurrentFlow.collect { value = it }
        }
    val speedAverage by
        produceState(initialValue = SpeedWidgetValue(null)) {
            speedAverageFlow.collect { value = it }
        }
    val speedMax by
        produceState(initialValue = SpeedWidgetValue(null)) {
            speedMaxFlow.collect { value = it }
        }
    LaunchedEffect(cameraSettings.autoCentre) {
        if (cameraSettings.autoCentre) {
            onCameraPanned(false)
        }
    }
    LaunchedEffect(cameraPanned, cameraSettings.autoCentre, panSequence) {
        if (cameraPanned && cameraSettings.autoCentre) {
            delay(NavigationCameraController.RECENTRE_DELAY_MILLIS)
            onCameraPanned(false)
        }
    }
    val guidance =
        remember(active, strings, units) {
            val route = active.activeRoute
            if (route == null) {
                null
            } else {
                val total = route.distanceMeters
                val along = (total - active.remainingDistanceMeters).coerceIn(0.0, total)
                val status =
                    when {
                        active.phase == NavigationPhase.Arrived -> GuidanceStatus.Arrived
                        active.relation == RouteRelation.OffRoute -> GuidanceStatus.OffRoute
                        else -> GuidanceStatus.Following
                    }
                guidancePanel(GuidanceInput(route, along, status, units), strings)
            }
        }
    val locationOn by rememberLocationOn(LocalContext.current)
    val navigationScreen =
        remember(
            active,
            locationOn,
            guidance,
            strings,
            units,
            speedCurrent,
            speedAverage,
            speedMax,
            navigationAlerts,
            fixture,
            cameraSettings,
            alertSettings,
            destination,
            vias,
        ) {
            navigationScreenState(
                NavigationScreenInput(
                    state = active,
                    panel = guidance,
                    speedCurrentMetersPerSecond =
                        fixture?.speedCurrentMetersPerSecond ?: speedCurrent.speedMetersPerSecond,
                    speedAverageMetersPerSecond =
                        fixture?.speedAverageMetersPerSecond ?: speedAverage.speedMetersPerSecond,
                    speedMaxMetersPerSecond =
                        fixture?.speedMaxMetersPerSecond ?: speedMax.speedMetersPerSecond,
                    alerts = fixture?.alerts ?: navigationAlerts.banners.map { it.banner },
                    destination = fixture?.destination ?: destination,
                    viaLabels = if (fixture == null) vias else emptyList(),
                    nextStopName = fixture?.nextStopName,
                    signalLost = fixture?.signalLost ?: navigationAlerts.signalLost,
                    locationOff = fixture == null && !locationOn,
                    camera = cameraSettings,
                    alertSettings = alertSettings,
                    units = units,
                ),
                strings,
                Locale.getDefault(),
                ZoneId.systemDefault(),
            ).copy(recentreVisible = cameraPanned)
        }
    // The card is spoken when the instruction changes, not when the distance
    // to it does; the edge states are spoken once each.
    var previousScreen by remember { mutableStateOf<NavigationScreenState?>(null) }
    var announcement by remember { mutableStateOf<NavigationAnnouncement?>(null) }
    var announcedIn by remember { mutableStateOf(strings) }
    LaunchedEffect(navigationScreen, strings) {
        val next =
            if (announcedIn === strings) {
                navigationAnnouncement(previousScreen, navigationScreen, strings)
            } else {
                repeatedAnnouncement(navigationScreen, strings)
            }
        announcedIn = strings
        previousScreen = navigationScreen
        if (next != null) {
            announcement = next
        }
    }
    val dismissArrival = {
        container.navigation.dismiss()
        container.navigationScreenFixture.clear()
        onSheetChange(NavigationSheet.Collapsed)
    }
    val arrived = navigationScreen.status == NavigationScreenStatus.Arrived
    // With the sheet closed, Back leaves the app and guidance goes on in the background.
    BackHandler(enabled = arrived || sheet != NavigationSheet.Collapsed) {
        when {
            arrived -> dismissArrival()
            sheet == NavigationSheet.Settings -> onSheetChange(NavigationSheet.Trip)
            else -> onSheetChange(NavigationSheet.Collapsed)
        }
    }
    NavigationScreenHost(
        state = navigationScreen,
        strings = strings,
        sheet = sheet,
        dark = dark,
        turnCard = { modifier ->
            GuidancePanelContent(navigationScreen.turn, strings, modifier)
        },
        onSheetChange = onSheetChange,
        onEnd = {
            container.navigation.stop()
            container.navigationScreenFixture.clear()
            onSheetChange(NavigationSheet.Collapsed)
        },
        onPause = { container.navigation.pause() },
        onResume = { container.navigation.resume() },
        onDone = dismissArrival,
        onRecentre = {
            onCameraPanned(false)
            navigationCamera.clearPan()
            active.fix?.position?.let { position ->
                scope.launch {
                    surface.host.animateCamera(CameraUpdate(center = position)).onFailure { error ->
                        Log.w(TAG, "navigation recentre rejected: $error")
                    }
                }
            }
        },
        onCameraAutoZoom = navigationCamera::setAutoZoom,
        onCameraAutoCentre = navigationCamera::setAutoCentre,
        onCameraTilt = { enabled -> scope.launch { navigationCamera.setTilt(enabled) } },
        onAlertSwitch = { switch, enabled ->
            container.alerts.setEnabled(switch.toAlertKind(), enabled)
        },
        onResetToProfile = {
            navigationCamera.setAutoZoom(true)
            navigationCamera.setAutoCentre(true)
            scope.launch { navigationCamera.setTilt(true) }
            container.alertSettings.activate(container.alertSettings.activeProfile())
        },
        onOpenAlerts = onOpenAlerts,
        modifier = Modifier.fillMaxSize(),
        announcement = announcement,
    )
}

/**
 * The scale bar over the map. It collects the camera itself, so a pan or a
 * zoom recomposes the bar alone and not the map screen around it. It keeps
 * only readings that lay out differently: a pan moves the bar by a fraction of
 * a pixel per frame, and relaying it out redrew the window on every map frame.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapScaleOverlay(
    surface: MapSurface,
    settings: UnitSettings?,
    modifier: Modifier,
) {
    val units = settings?.units?.collectAsState()?.value ?: UnitSystem.Metric
    val density = LocalDensity.current.density.toDouble()
    val reading by remember(surface, units, density) {
        surface.host.camera
            .map { camera -> scaleReading(camera, units, density) }
            .distinctUntilChanged()
    }.collectAsState(initial = remember(surface, units, density) { scaleReading(surface.host.camera.value, units, density) })
    val shown = reading ?: return
    MapScaleBar(
        label = scaleBarLabel(LocalContext.current, shown),
        widthDp = shown.widthDp.toFloat(),
        description = stringResource(R.string.map_scale_description),
        modifier = modifier,
    )
}

// maplibre-compose lays the map out in dp, so the ground scale is already
// metres per dp and needs no density conversion; [density] only snaps the width.
private fun scaleReading(
    camera: Camera,
    units: UnitSystem,
    density: Double,
): ScaleBarReading? =
    ScaleBar
        .reading(
            metersPerDp = WebMercator.metersPerPixel(camera.center.latitude, camera.zoom),
            units = units,
        )?.snappedToPixels(density)

/** The round distance and its unit, in the strings the current locale supplies. */
private fun scaleBarLabel(
    context: Context,
    reading: ScaleBarReading,
): String {
    val value = formatScaleBarValue(reading.value)
    return when (reading.unit) {
        ScaleBarUnit.Metres -> {
            context.getString(R.string.map_scale_metres, value)
        }

        ScaleBarUnit.Kilometres -> {
            context.getString(R.string.map_scale_kilometres, value)
        }

        ScaleBarUnit.Feet -> {
            context.resources.getQuantityString(R.plurals.map_scale_feet, reading.value.roundToInt(), value)
        }

        ScaleBarUnit.Miles -> {
            context.resources.getQuantityString(R.plurals.map_scale_miles, reading.value.roundToInt(), value)
        }
    }
}

private fun formatScaleBarValue(value: Double): String =
    if (value >= WHOLE_VALUE_MIN) {
        String.format(Locale.getDefault(), "%.0f", value)
    } else {
        String.format(Locale.getDefault(), "%.1f", value)
    }

/**
 * Fills a plan that just opened with the ends the map already knows: the
 * selected point as the destination and the user's position as the start. The
 * planner then asks only for what is missing.
 */
private suspend fun fillPlanEnds(
    container: AppContainer,
    from: GeoPoint?,
    to: GeoPoint?,
) {
    if (to != null) {
        setPlanPoint(container, RoutePlanRole.Destination, to, label = null)
        container.selectedPoint.clear()
    }
    if (from != null) {
        PlanFromPosition.set(from)
        setPlanPoint(container, RoutePlanRole.Start, from, label = null)
    }
}

/** Sends one picked point to the planner; the plugin requests the route. */
private suspend fun setPlanPoint(
    container: AppContainer,
    role: RoutePlanRole,
    position: GeoPoint,
    label: String?,
) {
    val stop = routeStopParams(RoutePlanPoint(position, label.orEmpty()))
    val params =
        buildJsonObject {
            put("role", if (role == RoutePlanRole.Start) "start" else "destination")
            for ((key, value) in stop) {
                put(key, value)
            }
        }
    invokePlannerCommand(container, RoutePlannerContract.setPoint, params)
}

private suspend fun invokePlannerCommand(
    container: AppContainer,
    id: CommandId,
    params: JsonObject,
) {
    container.commandBus.invoke(id, params).onFailure { error ->
        Log.w(TAG, "route planner $id failed: $error")
    }
}

/**
 * Records the preferences a route request carried, in the route log the app
 * already writes. Values are the stable settings spelling; no point, label or
 * other user data is logged.
 */
private fun logRoutePreferences(
    profile: RouteProfile,
    overridden: Boolean,
    options: RouteOptions,
) {
    Log.i(
        TAG,
        "route-preferences profile=${profile.name.lowercase()} " +
            "source=${if (overridden) "route" else "profile"} " +
            "hills=${options.hills.serializedValue} " +
            "busy_roads=${options.busyRoads.serializedValue} " +
            "rough_surfaces=${options.roughSurfaces.serializedValue} " +
            "steps=${options.steps.serializedValue} " +
            "trail_difficulty=${options.trailDifficulty.serializedValue}",
    )
}

/** Runs one map button; the app keeps the command bus and the map host. */
internal fun controlButton(
    id: CommandId,
    context: Context,
    mode: CameraMode,
    headingKnown: Boolean,
): ControlButton? =
    when (id) {
        MapControlCommands.ZOOM_IN -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_zoom_in_label),
                contentDescription = context.getString(R.string.control_zoom_in_description),
                icon = ControlIcon.Plus,
            )
        }

        MapControlCommands.ZOOM_OUT -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_zoom_out_label),
                contentDescription = context.getString(R.string.control_zoom_out_description),
                icon = ControlIcon.Minus,
            )
        }

        MapControlCommands.NORTH_UP -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_compass_label),
                contentDescription = context.getString(R.string.control_compass_description),
                icon = ControlIcon.Compass,
            )
        }

        MapControlCommands.FOLLOW -> {
            followButton(id, context, mode, headingKnown)
        }

        MapControlCommands.ROUTE_PLANNER -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_route_planner_label),
                contentDescription = context.getString(R.string.control_route_planner_description),
                icon = ControlIcon.Route,
            )
        }

        MapControlCommands.SAVED -> {
            ControlButton(
                id = id,
                label = context.getString(ShellStrings.string.map_layout_saved_label),
                contentDescription = context.getString(ShellStrings.string.map_layout_saved_content),
                icon = ControlIcon.Saved,
            )
        }

        MapControlCommands.TRACKS -> {
            ControlButton(
                id = id,
                label = context.getString(ShellStrings.string.map_layout_tracks_label),
                contentDescription = context.getString(ShellStrings.string.map_layout_tracks_content),
                icon = ControlIcon.Tracks,
            )
        }

        else -> {
            null
        }
    }

private fun followButton(
    id: CommandId,
    context: Context,
    mode: CameraMode,
    headingKnown: Boolean,
): ControlButton =
    when (mode) {
        CameraMode.Free -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_follow_label_free),
                contentDescription = context.getString(R.string.control_follow_description_free),
                icon = ControlIcon.Locate,
            )
        }

        CameraMode.Follow -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_follow_label_follow),
                contentDescription =
                    context.getString(
                        if (headingKnown) R.string.control_follow_description_follow else R.string.control_follow_description_follow_only,
                    ),
                icon = ControlIcon.Locate,
                active = true,
            )
        }

        CameraMode.Heading -> {
            ControlButton(
                id = id,
                label = context.getString(R.string.control_follow_label_heading),
                contentDescription = context.getString(R.string.control_follow_description_heading),
                icon = ControlIcon.Locate,
                active = true,
            )
        }
    }

/** A phone without any map: what is missing and the one step that fixes it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun TrackShareNotice(
    container: AppContainer,
    strings: Strings,
    modifier: Modifier = Modifier,
) {
    val notice by container.trackShare.notice.collectAsState()
    val share = notice ?: return
    val text = remember(share.outcome, strings) { trackImportNotice(share.outcome, strings) }
    TrackImportNoticeBar(
        notice = text,
        onOpen = { container.trackShare.openImported() },
        modifier = modifier,
    )
    LaunchedEffect(share.sequence) {
        delay(TRACK_IMPORT_NOTICE_MILLIS)
        container.trackShare.dismiss(share.sequence)
    }
}

@OptIn(FlowPreview::class)
@Suppress("ktlint:standard:function-naming")
@Composable
private fun UncoveredPlaceCard(
    container: AppContainer,
    sources: MapSources,
    modifier: Modifier,
) {
    // A pushed archive or the debug fixture has no border to compare with.
    if (sources.packs.isEmpty()) {
        return
    }
    val scope = rememberCoroutineScope()
    val place by
        produceState<UncoveredPlace?>(initialValue = null, container, sources) {
            val outlines = container.regionStore?.data?.map { it.outlines } ?: flowOf(emptyList())
            combine(container.mapSession.camera.debounce(MAP_SETTLE_MILLIS), outlines.distinctUntilChanged()) { camera, borders ->
                uncoveredPlace(camera, sources.oblasts, borders)
            }.distinctUntilChanged().flowOn(Dispatchers.Default).collect { value = it }
        }
    val shown = place ?: return
    val bytes by
        produceState<Long?>(initialValue = null, container, shown.region) {
            container.regionStore
                ?.data
                ?.map { data ->
                    data.catalog
                        ?.regions
                        ?.firstOrNull { it.id == shown.region }
                        ?.bytes
                }?.collect { size -> value = size }
        }
    val name =
        shown.region?.let { region ->
            OblastNames.of(region)?.let { if (LocalConfiguration.current.locales[0].language == "uk") it.uk else it.en }
        }
    EmptyMapCard(
        text = if (name != null) stringResource(R.string.map_no_oblast, name) else stringResource(R.string.map_no_place),
        button =
            when {
                name == null -> {
                    stringResource(R.string.map_no_data_download)
                }

                else -> {
                    bytes?.let { stringResource(R.string.map_no_oblast_download_size, (it / BYTES_PER_MB).roundToInt()) }
                        ?: stringResource(R.string.map_no_oblast_download)
                }
            },
        onDownload = {
            DownloadsScreenSession.show()
            shown.region?.let { region ->
                scope.launch {
                    container.commandBus
                        .invoke(DownloadsUiContract.selectRegion, buildJsonObject { put("region", region) })
                        .onFailure { error -> Log.w(TAG, "region sheet not opened: $error") }
                }
            }
        },
        modifier = modifier,
    )
}

/** Why the map is empty and the way to fill it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun EmptyMapCard(
    text: String,
    button: String,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape(NO_MAP_CORNER_DP.dp)
    Column(
        modifier =
            modifier
                .widthIn(max = NO_MAP_WIDTH_DP.dp)
                .sheetSurface(shape)
                .clip(shape)
                .background(colors.surface)
                .padding(NO_MAP_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(NO_MAP_PADDING_DP.dp),
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = colors.ink, fontSize = NO_MAP_TEXT_SP.sp),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = NO_MAP_BUTTON_DP.dp)
                    .clip(RoundedCornerShape((NO_MAP_BUTTON_DP / 2).dp))
                    .background(colors.accent)
                    .clickable(role = Role.Button, onClick = onDownload)
                    .padding(horizontal = NO_MAP_PADDING_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = button,
                style = TextStyle(color = colors.onAccent, fontSize = NO_MAP_TEXT_SP.sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

/** Clears the library's bottom bar. */
private const val LIBRARY_NOTICE_BOTTOM_DP = 96
private const val NO_MAP_CORNER_DP = 20

/** The camera has settled when it did not move for this long. */
private const val MAP_SETTLE_MILLIS = 400L
private const val NO_MAP_PADDING_DP = 16
private const val NO_MAP_WIDTH_DP = 360
private const val NO_MAP_TEXT_SP = 16
private const val NO_MAP_BUTTON_DP = 48

@Suppress("ktlint:standard:function-naming")
@Composable
private fun GlassNotice(
    text: String,
    modifier: Modifier,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            modifier
                .sheetSurface(RoundedCornerShape(BANNER_CORNER_DP.dp))
                .clip(RoundedCornerShape(BANNER_CORNER_DP.dp))
                .background(colors.glass)
                .padding(horizontal = BANNER_HORIZONTAL_DP.dp, vertical = BANNER_VERTICAL_DP.dp)
                // A notice appears on a state change (a two-finger tap, the
                // map's load), so a polite announcement never repeats per frame.
                .clearAndSetSemantics {
                    contentDescription = text
                    liveRegion = LiveRegionMode.Polite
                },
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = colors.ink, fontSize = BANNER_FONT_SP.sp),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** The distance the two-finger tap measured, in the unit the label names. */
internal fun formatDistance(
    context: Context,
    readout: DistanceReadout,
): String =
    when (readout.unit) {
        DistanceUnit.Metres -> {
            context.getString(
                R.string.map_distance_metres,
                formatDistanceValue(readout.value, METRE_DECIMALS),
            )
        }

        DistanceUnit.Kilometres -> {
            context.getString(
                R.string.map_distance_kilometres,
                formatDistanceValue(readout.value, KILOMETRE_DECIMALS),
            )
        }
    }

private fun formatDistanceValue(
    value: Double,
    decimals: Int,
): String = String.format(Locale.getDefault(), "%.${decimals}f", value)

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RegionProblemBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            modifier
                .floatingSurface(colors, RoundedCornerShape(BANNER_CORNER_DP.dp))
                .clip(RoundedCornerShape(BANNER_CORNER_DP.dp))
                .background(colors.dangerSoft)
                .padding(horizontal = BANNER_HORIZONTAL_DP.dp, vertical = BANNER_VERTICAL_DP.dp)
                // The banner appears when a mounted pack breaks, not per frame.
                .clearAndSetSemantics {
                    contentDescription = text
                    liveRegion = LiveRegionMode.Polite
                },
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = colors.danger, fontSize = BANNER_FONT_SP.sp),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private fun controlBarLabels(context: Context): ControlBarLabels =
    ControlBarLabels(
        edit = context.getString(R.string.control_edit_label),
        editDone = context.getString(R.string.control_edit_done_label),
        editDescription = context.getString(R.string.control_edit_description),
        editDoneDescription = context.getString(R.string.control_edit_done_description),
        add = context.getString(ShellStrings.string.map_layout_add),
        addDescription = context.getString(ShellStrings.string.map_layout_add_description),
        emptySlotDescription = context.getString(ShellStrings.string.map_layout_add_description),
    )

/** Runs one downloads command and logs a typed failure; the screen keeps its state. */
private suspend fun invokeDownloadsCommand(
    container: AppContainer,
    id: CommandId,
    params: JsonObject,
) {
    container.commandBus.invoke(id, params).onFailure { error ->
        Log.w(TAG, "downloads command $id failed: $error")
    }
}

/** Switches one plugin through `core.plugins.set_enabled` and logs a typed failure. */
private suspend fun setPluginEnabled(
    container: AppContainer,
    id: PluginId,
    enabled: Boolean,
) {
    val params =
        buildJsonObject {
            put("plugin", id.value)
            put("enabled", enabled)
        }
    container.commandBus.invoke(PluginManagement.setEnabled, params).onFailure { error ->
        Log.w(TAG, "plugin switch ${id.value} failed: $error")
    }
}

/**
 * Runs one lists command and logs a typed failure; the sheet keeps its state.
 * [onFailed] tells the user when nothing else on the screen would.
 */
private suspend fun invokeListsCommand(
    container: AppContainer,
    id: CommandId,
    params: JsonObject,
    onFailed: () -> Unit = {},
) {
    container.commandBus.invoke(id, params).onFailure { error ->
        Log.w(TAG, "lists command $id failed: $error")
        onFailed()
    }
}

private fun listParams(vararg pairs: Pair<String, String>): JsonObject =
    buildJsonObject {
        pairs.forEach { (key, value) -> put(key, value) }
    }

/** Runs one track library command and logs a typed failure; the screen keeps its state. */
private suspend fun invokeTrackLibraryCommand(
    container: AppContainer,
    context: Context,
    id: CommandId,
    params: JsonObject,
) {
    container.commandBus.invoke(id, params).onFailure { error ->
        Log.w(TAG, "track library command $id failed: $error")
        Toast.makeText(context, R.string.track_library_action_failed, Toast.LENGTH_SHORT).show()
    }
}

private suspend fun loadBundle(
    container: AppContainer,
    context: Context,
): MapBundle? {
    // Resolve the layer switches on the caller's IO dispatcher before the
    // screen collects them, so a settings read never lands on Main.
    container.pluginHost.load()
    container.contoursSettings.isEnabled()
    container.hikingRoutes.isEnabled()
    container.cyclingRoutes.isEnabled()
    container.rasterSettings.current()
    container.mapStyleSettings.current()
    container.mapLabelSettings.options
    // The search field needs every mounted pack's section before the first
    // keystroke; this reads the store on the caller's IO dispatcher and then
    // follows it, so a pack installed later needs no restart.
    container.startSearchIndexes()
    val sources = MapSources.resolve(context, container.regionsRoot)
    val meadow = loadStyle(container, MEADOW_STYLE_PLUGIN, MEADOW) ?: return null
    // A missing Trail plugin leaves Trail drawing the Meadow style, and a
    // missing dark variant keeps its light variant rather than no map.
    val meadowDark = loadStyle(container, MEADOW_STYLE_PLUGIN, MEADOW_DARK) ?: meadow
    val trail = loadStyle(container, TRAIL_STYLE_PLUGIN, TRAIL) ?: meadow
    val trailDark = loadStyle(container, TRAIL_STYLE_PLUGIN, TRAIL_DARK) ?: trail
    return MapBundle(
        styles =
            mapOf(
                MEADOW to meadow,
                MEADOW_DARK to meadowDark,
                TRAIL to trail,
                TRAIL_DARK to trailDark,
            ),
        sources = sources,
        camera = container.lastCamera() ?: sources.camera,
    )
}

private suspend fun loadStyle(
    container: AppContainer,
    plugin: PluginId,
    styleId: StyleId,
): MapStyle? {
    val result =
        container.providerRegistry.invoke(plugin, MapLayerContract.REFERENCE) { provider ->
            val mapLayers = provider as? MapLayerProvider ?: return@invoke null
            val style = mapLayers.styles().firstOrNull { it.id == styleId } ?: return@invoke null
            MapStyle(style, mapLayers.layers(style.id))
        }
    return (result as? Outcome.Success)?.value
}

/**
 * The line the map draws over the route. An active guidance session draws the
 * canon's one plain line (round 5's navigation screen). The preview keeps the
 * profile's colour and only marks steps and unpaved parts (round 8
 * `x-route-preview`); the slope colours belong to the details with their chart.
 * The read takes the same theme as the map, so a night map gets the round-10
 * dark palette.
 */
internal fun routeLineDrawing(
    navigationActive: Boolean,
    detailsShown: Boolean,
    dark: Boolean,
): RouteLineDrawing =
    when {
        navigationActive -> RouteLineDrawing.Plain
        detailsShown -> RouteLineDrawing.Coloured(mode = RouteColourMode.Slope, dark = dark)
        else -> RouteLineDrawing.Coloured(mode = RouteColourMode.Route, dark = dark)
    }

/** The colour [profile] has everywhere in the app, as the map's `#RRGGBB`. */
internal fun routeLineColour(
    colors: ProfileColors,
    profile: RouteProfile,
): String {
    val color =
        when (profile) {
            RouteProfile.Walk, RouteProfile.Car -> colors.walk
            RouteProfile.Bike -> colors.bike
            RouteProfile.Hike -> colors.hike
        }
    return "#%06X".format(Locale.ROOT, color.toArgb() and RGB_MASK)
}

private const val RGB_MASK = 0xFFFFFF

/**
 * The route the map draws. A trip draws its own route, which may be a reroute
 * that no planned route matches; the map draws the plan only when no trip owns
 * it, so a route left on the engine after a trip ends never replaces the plan.
 */
internal fun mapRouteToDraw(
    navigationActive: Boolean,
    activeRoute: Route?,
    plannedRoute: Route?,
): Route? = if (navigationActive) activeRoute else plannedRoute

/**
 * The height the bottom sheet covers once it has stopped growing, in pixels.
 *
 * The planner reports its height after its first layout, and the route
 * options below it settle a moment later. A fit started at the first report
 * would frame the route for a sheet that is still short, so this waits until
 * the inset has held for [INSET_SETTLE_MS]. It gives up after
 * [INSET_SETTLE_TIMEOUT_MS] with 0, which fits the whole viewport.
 */
@OptIn(FlowPreview::class)
internal suspend fun settledBottomInsetPx(insets: Flow<Int>): Int =
    withTimeoutOrNull(INSET_SETTLE_TIMEOUT_MS) {
        insets.debounce(INSET_SETTLE_MS).first { inset -> inset > 0 }
    } ?: 0

/**
 * Fits the camera once the sheet has settled, unless [movement] changed while
 * waiting. A pan or zoom during the wait is the user's, and a late fit would
 * snatch it back.
 *
 * [movement] is the camera itself by default. A caller that stops following
 * first passes a count of the user's own pans: the engine still reports the
 * last followed position after the stop, and the camera alone cannot tell that
 * from a pan.
 *
 * The sheet can still grow after it first held its height, because its route
 * summary and warnings arrive later. For [INSET_REFIT_WINDOW_MS] after the
 * first fit, every new settled height fits again, as long as [movement] holds
 * the value it had once the previous fit came to rest.
 */
@OptIn(FlowPreview::class)
internal suspend fun fitAfterSheetSettles(
    insets: Flow<Int>,
    camera: StateFlow<Camera>,
    movement: StateFlow<Any> = camera,
    fit: suspend (sheetPx: Int) -> Unit,
) {
    val before = movement.value
    var fittedPx = settledBottomInsetPx(insets)
    if (movement.value != before) {
        return
    }
    fit(fittedPx)
    awaitSettled(camera)
    var expected = movement.value
    withTimeoutOrNull(INSET_REFIT_WINDOW_MS) {
        insets
            .debounce(INSET_SETTLE_MS)
            .filter { inset -> inset > 0 && inset != fittedPx }
            .takeWhile { movement.value == expected }
            .collect { inset ->
                fit(inset)
                fittedPx = inset
                awaitSettled(camera)
                expected = movement.value
            }
    }
}

/**
 * Waits until the camera's animation stopped. The fit animates, so a read right
 * after it still shows the position the animation started from, and that would
 * make every later comparison fail.
 */
@OptIn(FlowPreview::class)
private suspend fun awaitSettled(camera: StateFlow<Camera>) {
    withTimeoutOrNull(INSET_SETTLE_TIMEOUT_MS) { camera.debounce(INSET_SETTLE_MS).first() }
}

private const val INSET_SETTLE_MS = 150L
private const val INSET_SETTLE_TIMEOUT_MS = 1_500L
private const val INSET_REFIT_WINDOW_MS = 3_000L
private const val MY_POSITION_KEY = "route_summary_my_position"

/**
 * The route a trip draws. A shown fixture owns the screen, so its state is the
 * source and the live state, which holds no route under the debug fixture, is
 * ignored. Without a fixture the live state is the source. One flow feeds the
 * one drawing effect, so nothing else clears or replaces the line.
 */
internal fun navigationRoutes(
    fixture: Flow<NavigationScreenFixture?>,
    live: Flow<NavigationState>,
): Flow<Route?> = combine(fixture, live) { shown, state -> (shown?.state ?: state).activeRoute }

/**
 * The straight way from the user back to the line they left: a followed track,
 * or a route until a new one replaces it. Empty on the line.
 */
internal fun approachLine(state: NavigationState): List<GeoPoint> {
    if (state.phase != NavigationPhase.Following || state.relation != RouteRelation.OffRoute) {
        return emptyList()
    }
    return listOfNotNull(state.fix?.position, state.nearestRoutePoint).takeIf { it.size == 2 }.orEmpty()
}

/** The phases that keep the navigation screen on top of the map. */
private fun NavigationPhase.isActiveNavigation(): Boolean =
    this == NavigationPhase.Following ||
        this == NavigationPhase.Rerouting ||
        this == NavigationPhase.Paused ||
        this == NavigationPhase.Arrived

/**
 * The gate's value at this instant, so a screen re-created mid-trip shows the
 * navigation overlay on its first frame. It reads the two holders' current
 * values and observes neither; the flows collected by the composition keep the
 * answer current from then on.
 */
private fun activeNavigationNow(container: AppContainer): Boolean =
    isNavigationActive(
        container.navigationScreenFixture.state.value,
        container.navigation.state.value,
    )

/**
 * Whether the navigation screen owns the map. A shown fixture owns it whatever
 * the live phase, so the golden harness and the emulator acceptance can draw
 * the screen without a session; otherwise only an active phase does.
 *
 * The map screen reads this coarse answer, never the state it comes from, so a
 * fix does not recompose the map content.
 */
internal fun isNavigationActive(
    fixture: NavigationScreenFixture?,
    state: NavigationState,
): Boolean = fixture != null || state.phase.isActiveNavigation()

/**
 * Why the app has no position, and the settings screen that changes it (T-0639).
 * A small card over the map, not a dialog: it never blocks the screen and it has
 * one action. Tapping it clears the one-shot event.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun LocationNotice(
    colors: ShellColors,
    title: String,
    message: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .floatingSurface(colors, RoundedCornerShape(12.dp))
                .background(colors.surface, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(
            text = title,
            style = TextStyle(color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = message,
            style = TextStyle(color = colors.muted, fontSize = 13.sp),
        )
        BasicText(
            text = stringResource(R.string.nav_permission_open_settings),
            style = TextStyle(color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            modifier =
                Modifier
                    .background(colors.soft, RoundedCornerShape((MapControlMetrics.TAP_TARGET_DP / 2).dp))
                    .clickable(role = Role.Button, onClick = onOpenSettings)
                    .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                    .padding(horizontal = 16.dp)
                    .wrapContentHeight(),
        )
    }
}

/** One request to say that the phone's location is off, with what it is needed for. */
private class LocationOffNotice(
    @param:StringRes val message: Int,
)

/** Follows the phone's location switch while the screen is up. */
@Composable
private fun rememberLocationOn(context: Context): State<Boolean> {
    val on = remember(context) { mutableStateOf(isLocationOn(context)) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    receiverContext: Context,
                    intent: Intent,
                ) {
                    on.value = isLocationOn(context)
                }
            }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(LocationManager.MODE_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        on.value = isLocationOn(context)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return on
}

/** Whether the phone's location switch is on, whatever this app may read. */
private fun isLocationOn(context: Context): Boolean = context.getSystemService(LocationManager::class.java)?.isLocationEnabled != false

/**
 * The message a refused guidance start shows. A denied location permission is
 * the one refusal the user can act on, so it names the permission; every other
 * failure stays the generic "start unavailable".
 */
internal fun guidanceStartFailureMessage(error: AppError): Int =
    if (error == AppError.PermissionDenied) {
        R.string.location_permission_denied
    } else {
        R.string.route_planner_start_unavailable
    }

/** The alert host switch a navigation-screen chip owns. */
private fun NavigationAlertSwitch.toAlertKind(): AlertKind =
    when (this) {
        NavigationAlertSwitch.Signal -> AlertKind.SignalLost
        NavigationAlertSwitch.Reroute -> AlertKind.Rerouted
        NavigationAlertSwitch.OffRoute -> AlertKind.OffRoute
        NavigationAlertSwitch.Arrival -> AlertKind.Arrived
        NavigationAlertSwitch.Tunnel -> AlertKind.Tunnel
        NavigationAlertSwitch.Crossing -> AlertKind.RailwayCrossing
        NavigationAlertSwitch.Hazard -> AlertKind.Hazard
    }

/**
 * The only writer of the window status bar on the map screen. The theme and the
 * navigation status feed one decision, so a theme change made while a
 * navigation screen is open cannot overwrite the card colour. The live status
 * is a distinct flow: a fix that leaves the card state unchanged does not
 * recompose this owner.
 *
 * MainActivity passes its own instance down (T-0642). A composition local
 * resolved to null here on the capture path, so the old owner took the empty
 * dispose branch and never wrote a colour. The applied spec is logged so a
 * fixture capture can assert the write without reading pixels.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun MapStatusBarOwner(
    container: AppContainer,
    activity: Activity,
    navigationActive: Boolean,
    fixture: NavigationScreenFixture?,
) {
    val colors = LocalShellColors.current
    val liveStatus by
        remember(container) {
            container.navigation.state
                .map(::navigationStatus)
                .distinctUntilChanged()
        }.collectAsState(initial = null)
    val status =
        if (!navigationActive) {
            null
        } else {
            fixture?.state?.let(::navigationStatus) ?: liveStatus
        }
    val spec = statusBarSpec(status, colors)
    DisposableEffect(activity, spec) {
        Log.i(TAG, "status-bar applied argb=${spec.argb} lightIcons=${spec.lightIcons}")
        activity.applyStatusBar(spec)
        onDispose { activity.restoreStatusBar() }
    }
}

// Only the icon appearance changes. On API 29 and lower the edge-to-edge
// layout from MainActivity lives in the same visibility flags, and replacing
// them made the platform pad the content for both system bars, under
// Compose's own bar padding (round 2 N1).
@Suppress("DEPRECATION")
private fun Activity.applyStatusBar(spec: StatusBarSpec) {
    window.statusBarColor = spec.argb
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = spec.lightIcons
}

@Suppress("DEPRECATION")
private fun Activity.restoreStatusBar() {
    window.statusBarColor = android.graphics.Color.BLACK
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
}

private const val BYTES_PER_MB = 1_000_000.0
