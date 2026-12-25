package nl.r1a.grassmaps.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import nl.r1a.grassmaps.plugin.api.contract.StreamId
import nl.r1a.grassmaps.plugin.api.host.StreamAccess
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.widget.AltitudeWidgetValue
import nl.r1a.grassmaps.plugin.api.widget.CoordinatesWidgetValue
import nl.r1a.grassmaps.plugin.api.widget.GpsInfoWidgetValue
import nl.r1a.grassmaps.plugin.api.widget.SpeedWidgetValue
import nl.r1a.grassmaps.plugins.info.widgets.InfoWidgetsContract
import nl.r1a.grassmaps.plugins.point.info.PointInfoContract
import nl.r1a.grassmaps.plugins.point.info.SelectedPointValue
import nl.r1a.grassmaps.ui.shell.GridWidget
import nl.r1a.grassmaps.ui.shell.WidgetCell
import nl.r1a.grassmaps.ui.shell.WidgetGrid
import nl.r1a.grassmaps.ui.shell.WidgetLayout
import java.util.Locale

/**
 * The info widgets at the top of the map (T-0605). It draws the layout of the
 * active profile and sends every edit to that profile's
 * [WidgetLayoutController]. The grid cannot be edited until the stored layout
 * was read. The active profile is read when the grid enters the composition: a
 * trip activates its profile, and the grid is not drawn during a trip.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun WidgetGridHost(
    container: AppContainer,
    strings: Strings,
    units: UnitSystem,
    isEditing: Boolean,
    pointShown: Boolean,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = rememberActiveWidgetController(container)
    val state by controller.state.collectAsState()
    val showsEdit = isEditing && state.isEditable
    // An open place card says how far its own place is; a second distance beside it, to another point, misleads.
    val layout = if (pointShown || showsEdit) state.layout else state.layout.remove(GridWidget.SelectedPoint)
    val cells = rememberWidgetCells(container, strings, layout, showsEdit, units)
    WidgetGrid(
        cells = cells,
        isEditing = showsEdit,
        labels = remember(strings) { widgetGridLabels(strings) },
        onRemove = { widget -> controller.edit { it.remove(widget) } },
        onMove = { widget, delta -> controller.edit { it.move(widget, delta) } },
        onClear = { widget -> if (widget == GridWidget.SelectedPoint) container.selectedPoint.clear() },
        onOpenPicker = onOpenPicker,
        modifier = modifier,
    )
}

/** The widget layout controller of the active profile, loaded once per profile. */
@Composable
internal fun rememberActiveWidgetController(container: AppContainer): WidgetLayoutController {
    val profile by container.activeProfile.active.collectAsState()
    val controller = remember(container, profile.profileId) { container.widgetLayoutController(profile.profileId) }
    LaunchedEffect(controller) { controller.load() }
    return controller
}

/**
 * The cells of [layout] with their live values. The map's grid and the
 * chevron sheet's cards read the same cells, so both show the same values.
 */
@Composable
internal fun rememberWidgetCells(
    container: AppContainer,
    strings: Strings,
    layout: WidgetLayout,
    isEditing: Boolean,
    units: UnitSystem,
): List<WidgetCell> {
    val readings = rememberWidgetReadings(container, layout)
    return remember(layout, readings, isEditing, strings, units) {
        widgetCells(layout, readings, isEditing, strings, Locale.getDefault(), units)
    }
}

/** The latest value of each stream whose widget [layout] shows. The other streams are not subscribed. */
@Composable
private fun rememberWidgetReadings(
    container: AppContainer,
    layout: WidgetLayout,
): WidgetReadings {
    val access = container.streamAccess
    val altitude by shownStream<AltitudeWidgetValue>(access, layout, GridWidget.Altitude, InfoWidgetsContract.altitudeStream)
    val gps by shownStream<GpsInfoWidgetValue>(access, layout, GridWidget.GpsAccuracy, InfoWidgetsContract.gpsStream)
    val coordinates by shownStream<CoordinatesWidgetValue>(
        access,
        layout,
        GridWidget.Coordinates,
        InfoWidgetsContract.coordinatesStream,
    )
    val current by shownStream<SpeedWidgetValue>(access, layout, GridWidget.SpeedCurrent, InfoWidgetsContract.speedCurrentStream)
    val average by shownStream<SpeedWidgetValue>(access, layout, GridWidget.SpeedAverage, InfoWidgetsContract.speedAverageStream)
    val max by shownStream<SpeedWidgetValue>(access, layout, GridWidget.SpeedMax, InfoWidgetsContract.speedMaxStream)
    val selected by shownStream<SelectedPointValue>(access, layout, GridWidget.SelectedPoint, PointInfoContract.selectionStream)
    return WidgetReadings(altitude, gps, coordinates, current, average, max, selected ?: SelectedPointValue())
}

@Composable
private inline fun <reified T : Any> shownStream(
    access: StreamAccess,
    layout: WidgetLayout,
    widget: GridWidget,
    stream: StreamId,
): State<T?> {
    val isShown = widget in layout.widgets
    val flow: Flow<T?> = remember(access, isShown) { if (isShown) access.subscribe<T>(stream) else flowOf(null) }
    return flow.collectAsState(initial = null)
}
