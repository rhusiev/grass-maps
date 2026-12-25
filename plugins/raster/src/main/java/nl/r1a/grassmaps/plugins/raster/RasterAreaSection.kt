package nl.r1a.grassmaps.plugins.raster

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.ui.api.ListIconButton
import nl.r1a.grassmaps.plugin.ui.api.ListSectionLabel
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchRow
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons

private const val DEFAULT_FROM_ZOOM = 8
private const val DEFAULT_TO_ZOOM = 12

/** What the offline section needs from the app. */
data class RasterAreaSectionModel(
    val items: List<RasterAreaItem>,
    val areasShown: Boolean,
    val state: RasterAreaDownloadState,
    val onlineEnabled: Boolean,
    val source: RasterSource,
    val viewBounds: BoundingBox?,
    val freeBytes: Long?,
)

/** The callbacks of the offline section. */
data class RasterAreaSectionActions(
    val onAreasShownChange: (Boolean) -> Unit,
    val onDownload: (RasterAreaPlan, String) -> Unit,
    val onCancel: () -> Unit,
    val onDelete: (String) -> Unit,
    val onAcknowledge: () -> Unit,
)

/**
 * The offline raster areas inside the Layers sheet (T-0513): the installed
 * areas, then the area on screen with its size and the button that saves it.
 * A source that forbids saving gets no controls, so they cannot promise it.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RasterAreaSection(
    model: RasterAreaSectionModel,
    actions: RasterAreaSectionActions,
) {
    val canSave = model.onlineEnabled && model.source.offlineDownload == OfflineTileDownload.ALLOWED
    val idle = model.state is RasterAreaDownloadState.Idle
    if (model.items.isEmpty() && idle && !canSave) {
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp)) {
        ListSectionLabel(stringResource(R.string.map_raster_areas_title))
        InstalledAreas(model, actions)
        if (!idle) {
            DownloadState(model.state, actions)
        } else if (canSave) {
            NewArea(model, actions)
        }
    }
}

/** The area on screen: its zoom range, what it costs, and the button or the reason there is none. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun NewArea(
    model: RasterAreaSectionModel,
    actions: RasterAreaSectionActions,
) {
    val context = LocalContext.current
    val colors = LocalShellColors.current
    var fromZoom by remember(model.source) { mutableIntStateOf(DEFAULT_FROM_ZOOM.coerceIn(model.source.minZoom, model.source.maxZoom)) }
    var toZoom by remember(model.source) { mutableIntStateOf(DEFAULT_TO_ZOOM.coerceIn(fromZoom, model.source.maxZoom)) }
    val plan =
        remember(model.source, model.viewBounds, fromZoom, toZoom) {
            model.viewBounds?.let { RasterAreaPlan.of(model.source, it, fromZoom, toZoom) }
        } ?: return
    ZoomStepper(R.string.map_raster_area_from, fromZoom, model.source.minZoom..toZoom) { fromZoom = it }
    ZoomStepper(R.string.map_raster_area_to, toZoom, fromZoom..model.source.maxZoom) { toZoom = it }
    PanelText(
        stringResource(R.string.map_raster_area_estimate, plan.tileCount, Formatter.formatShortFileSize(context, plan.estimatedBytes)),
        colors.ink,
    )
    model.freeBytes?.let { free ->
        PanelText(stringResource(R.string.map_raster_area_free, Formatter.formatShortFileSize(context, free)), colors.muted)
    }
    val refusal = plan.refusalFor(model.freeBytes)
    if (refusal == null) {
        val name = sourceLabel(plan.source)
        PanelButton(stringResource(R.string.map_raster_area_download)) { actions.onDownload(plan, name) }
    } else {
        PanelText(refusalText(refusal), colors.ink)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun InstalledAreas(
    model: RasterAreaSectionModel,
    actions: RasterAreaSectionActions,
) {
    val context = LocalContext.current
    val colors = LocalShellColors.current
    if (model.items.isEmpty()) {
        return
    }
    model.items.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                PanelText(item.name, colors.ink)
                PanelText(
                    stringResource(
                        R.string.map_raster_area_row,
                        item.tileCount,
                        Formatter.formatShortFileSize(context, item.bytes),
                        item.minZoom,
                        item.maxZoom,
                    ),
                    colors.muted,
                )
                LicenceLines(item.licence)
            }
            ListIconButton(
                colors = colors,
                icon = ShellIcons.Trash,
                label = stringResource(R.string.map_raster_area_delete),
                filled = false,
                onClick = {
                    actions.onDelete(item.id)
                    // "Area saved" must not outlive the area it speaks of.
                    if (model.state == RasterAreaDownloadState.Done) {
                        actions.onAcknowledge()
                    }
                },
            )
        }
    }
    ListSwitchRow(stringResource(R.string.map_raster_areas_show), model.areasShown, actions.onAreasShownChange)
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun refusalText(refusal: RasterAreaPlan.Refusal): String =
    when (refusal) {
        RasterAreaPlan.Refusal.SourceForbidsOffline -> {
            stringResource(R.string.map_raster_area_refused_source)
        }

        RasterAreaPlan.Refusal.NoLicence -> {
            stringResource(R.string.map_raster_area_refused_licence)
        }

        RasterAreaPlan.Refusal.TooManyTiles -> {
            stringResource(R.string.map_raster_area_refused_tiles, RasterAreaPlan.MAX_TILES)
        }

        RasterAreaPlan.Refusal.TooManyBytes -> {
            stringResource(R.string.map_raster_area_refused_bytes, RasterAreaPlan.MAX_BYTES / BYTES_PER_MIB)
        }

        RasterAreaPlan.Refusal.NotEnoughSpace -> {
            stringResource(R.string.map_raster_area_refused_space)
        }
    }

/** The licence name, its link text and the non-commercial notice, shown online and offline. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun LicenceLines(licence: RasterLicence) {
    PanelText(stringResource(R.string.map_raster_licence, licence.name), LocalShellColors.current.muted)
    if (licence.url.isNotBlank()) {
        PanelText(licence.url, LocalShellColors.current.muted)
    }
    if (licence.isNonCommercial) {
        PanelText(stringResource(R.string.map_raster_licence_nc), LocalShellColors.current.ink)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ZoomStepper(
    label: Int,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    val colors = LocalShellColors.current
    val text = stringResource(label, value)
    Row(
        horizontalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) { PanelText(text, colors.ink) }
        ListIconButton(
            colors = colors,
            icon = ShellIcons.Minus,
            label = "$text. ${stringResource(R.string.map_raster_area_less)}",
            enabled = value > range.first,
            onClick = { onChange(value - 1) },
        )
        ListIconButton(
            colors = colors,
            icon = ShellIcons.Plus,
            label = "$text. ${stringResource(R.string.map_raster_area_more)}",
            enabled = value < range.last,
            onClick = { onChange(value + 1) },
        )
    }
}

/** A running download with Cancel, or how the last one ended until the user has read it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun DownloadState(
    state: RasterAreaDownloadState,
    actions: RasterAreaSectionActions,
) {
    val ink = LocalShellColors.current.ink
    when (state) {
        is RasterAreaDownloadState.Running -> {
            PanelText(stringResource(R.string.map_raster_area_progress, state.progress.done, state.progress.total), ink)
            PanelButton(stringResource(R.string.map_raster_area_cancel), onClick = actions.onCancel)
        }

        is RasterAreaDownloadState.Failed -> {
            PanelText(failureText(state.reason), ink)
            PanelButton(stringResource(R.string.map_raster_area_dismiss), onClick = actions.onAcknowledge)
        }

        RasterAreaDownloadState.Done -> {
            PanelText(stringResource(R.string.map_raster_area_done), ink)
            PanelButton(stringResource(R.string.map_raster_area_dismiss), onClick = actions.onAcknowledge)
        }

        RasterAreaDownloadState.Idle -> {
            Unit
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun failureText(reason: RasterAreaFailure): String =
    stringResource(
        when (reason) {
            RasterAreaFailure.SwitchOff -> R.string.map_raster_area_needs_online
            RasterAreaFailure.Network -> R.string.map_raster_area_failed_network
            RasterAreaFailure.Refused -> R.string.map_raster_area_failed_refused
            RasterAreaFailure.NotEnoughSpace -> R.string.map_raster_area_refused_space
            RasterAreaFailure.TooLarge -> R.string.map_raster_area_failed_too_large
            RasterAreaFailure.Cancelled -> R.string.map_raster_area_cancelled
            RasterAreaFailure.Other -> R.string.map_raster_area_failed_other
        },
    )

private const val BYTES_PER_MIB = 1024L * 1024L
