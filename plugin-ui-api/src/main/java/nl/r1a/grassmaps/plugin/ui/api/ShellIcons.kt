@file:Suppress("ktlint:standard:function-naming")

package nl.r1a.grassmaps.plugin.ui.api

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The shell's drawn icons, one vector each, built from the round-5 to round-9
 * prototype paths. A glyph is decoration beside a label or inside a described
 * control, so every icon is tinted by its caller from [ShellColors] and clears
 * semantics. Keeping the vectors here gives the shell and its UI plugins one
 * source instead of a separate copy in each module.
 */
object ShellIcons {
    val Close =
        icon("close") {
            stroked {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    val ChevronUp =
        icon("chev_up") {
            stroked {
                moveTo(6f, 14.5f)
                lineTo(12f, 8.5f)
                lineTo(18f, 14.5f)
            }
        }
    val ChevronDown =
        icon("chev_down") {
            stroked {
                moveTo(6f, 9.5f)
                lineTo(12f, 15.5f)
                lineTo(18f, 9.5f)
            }
        }
    val ChevronLeft =
        icon("chev_left") {
            stroked {
                moveTo(14.5f, 6f)
                lineTo(8.5f, 12f)
                lineTo(14.5f, 18f)
            }
        }
    val ChevronRight =
        icon("chev_right") {
            stroked {
                moveTo(9.5f, 6f)
                lineTo(15.5f, 12f)
                lineTo(9.5f, 18f)
            }
        }
    val Check =
        icon("check") {
            stroked {
                moveTo(5f, 12.5f)
                lineTo(10f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    val Play =
        icon("play") {
            filled {
                moveTo(8f, 5f)
                lineTo(8f, 19f)
                lineTo(19f, 12f)
                close()
            }
        }

    val Pause =
        icon("pause") {
            stroked {
                moveTo(9f, 5.5f)
                lineTo(9f, 18.5f)
                moveTo(15f, 5.5f)
                lineTo(15f, 18.5f)
            }
        }

    val Search =
        icon("search") {
            stroked { circle(11f, 11f, 6.5f) }
            stroked {
                moveTo(16f, 16f)
                lineTo(20.5f, 20.5f)
            }
        }

    val Locate =
        icon("locate") {
            stroked { circle(12f, 12f, 7f) }
            filled { circle(12f, 12f, 2.6f) }
            stroked {
                moveTo(12f, 2f)
                lineTo(12f, 5f)
                moveTo(12f, 19f)
                lineTo(12f, 22f)
                moveTo(2f, 12f)
                lineTo(5f, 12f)
                moveTo(19f, 12f)
                lineTo(22f, 12f)
            }
        }

    // The widget card glyphs, traced from round 9 `k-half`
    // (round9/_build/ui.py `altitude` and `gps`). The GPS ring's dashes are
    // drawn as arcs, because a vector path has no dash effect.
    val Altitude =
        icon("altitude") {
            stroked {
                moveTo(2.5f, 20f)
                lineTo(9.5f, 8.5f)
                lineTo(13f, 14.2f)
                moveTo(11.5f, 20f)
                lineTo(21.5f, 20f)
                moveTo(17.5f, 4f)
                lineTo(17.5f, 15.5f)
                moveTo(14.5f, 7f)
                lineTo(17.5f, 4f)
                lineTo(20.5f, 7f)
            }
        }

    val Gps =
        icon("gps") {
            stroked { circle(12f, 12f, 3f) }
            stroked { dashedCircle(12f, 12f, GPS_RING_RADIUS, GPS_RING_DASHES) }
        }

    val Flag =
        icon("flag") {
            stroked {
                moveTo(5.5f, 21f)
                lineTo(5.5f, 4f)
                moveTo(5.5f, 4.5f)
                lineTo(16.5f, 4.5f)
                lineTo(14.3f, 8.2f)
                lineTo(16.5f, 12f)
                lineTo(5.5f, 12f)
            }
        }

    val Via =
        icon("via") {
            stroked { circle(12f, 12f, 3f) }
            stroked {
                moveTo(12f, 3f)
                lineTo(12f, 9f)
                moveTo(12f, 15f)
                lineTo(12f, 21f)
            }
        }

    val Speed =
        icon("speed") {
            stroked {
                moveTo(4.5f, 17.5f)
                arcTo(8f, 8f, 0f, true, true, 19.5f, 17.5f)
                moveTo(12f, 14f)
                lineTo(16f, 9.5f)
            }
        }

    val Tune =
        icon("tune") {
            stroked {
                moveTo(4f, 7f)
                lineTo(13f, 7f)
                moveTo(17f, 7f)
                lineTo(20f, 7f)
                moveTo(4f, 17f)
                lineTo(7f, 17f)
                moveTo(11f, 17f)
                lineTo(20f, 17f)
            }
            stroked {
                circle(15f, 7f, 2f)
                circle(9f, 17f, 2f)
            }
        }

    val Download =
        icon("download") {
            stroked {
                moveTo(12f, 4f)
                lineTo(12f, 15f)
                moveTo(7f, 10.5f)
                lineTo(12f, 15.5f)
                lineTo(17f, 10.5f)
                moveTo(5f, 20f)
                lineTo(19f, 20f)
            }
        }

    val Refresh =
        icon("refresh") {
            stroked {
                moveTo(19.5f, 12f)
                arcToRelative(7.5f, 7.5f, 0f, true, true, -2.2f, -5.3f)
                moveTo(19.5f, 4.5f)
                lineTo(19.5f, 8.5f)
                lineTo(15.5f, 8.5f)
            }
        }

    val Trash =
        icon("trash") {
            stroked {
                moveTo(4.5f, 6.5f)
                lineTo(19.5f, 6.5f)
                moveTo(9.5f, 6.5f)
                lineTo(9.5f, 4.5f)
                lineTo(14.5f, 4.5f)
                lineTo(14.5f, 6.5f)
                moveTo(6.5f, 6.5f)
                lineTo(7.5f, 20f)
                lineTo(16.5f, 20f)
                lineTo(17.5f, 6.5f)
            }
        }

    val Wifi =
        icon("wifi") {
            stroked {
                moveTo(2.5f, 9f)
                arcToRelative(14f, 14f, 0f, false, true, 19f, 0f)
                moveTo(5.5f, 12.5f)
                arcToRelative(9.5f, 9.5f, 0f, false, true, 13f, 0f)
                moveTo(8.6f, 16f)
                arcToRelative(5f, 5f, 0f, false, true, 6.8f, 0f)
            }
            filled { circle(12f, 19f, 1.2f) }
        }

    val Server =
        icon("server") {
            stroked {
                moveTo(5f, 4f)
                lineTo(19f, 4f)
                lineTo(20.5f, 5.5f)
                lineTo(20.5f, 9.5f)
                lineTo(19f, 11f)
                lineTo(5f, 11f)
                lineTo(3.5f, 9.5f)
                lineTo(3.5f, 5.5f)
                close()
                moveTo(5f, 13f)
                lineTo(19f, 13f)
                lineTo(20.5f, 14.5f)
                lineTo(20.5f, 18.5f)
                lineTo(19f, 20f)
                lineTo(5f, 20f)
                lineTo(3.5f, 18.5f)
                lineTo(3.5f, 14.5f)
                close()
            }
            filled {
                circle(7.5f, 7.5f, 1.2f)
                circle(7.5f, 16.5f, 1.2f)
            }
        }

    /** Canon round 4 `language`. */
    val Language =
        pathIcon(
            name = "language",
            strokes =
                "M4 5.5h9M8.5 3.5v2M6 5.5c.6 3.2 2.6 5.6 6 7M11 5.5c-.8 3.6-3 6.2-7 7.5" +
                    "M12.5 20.5l4-9.5 4 9.5M14 17h5",
        )

    /** Canon round 4 `palette`. */
    val Palette =
        pathIcon(
            name = "palette",
            strokes =
                "M12 3.5a8.5 8.5 0 1 0 0 17c1.2 0 1.8-.8 1.8-1.7 0-1.2-1-1.6-1-2.6s.8-1.7 1.8-1.7h2.2" +
                    "a3.7 3.7 0 0 0 3.7-3.7C20.5 6.8 16.7 3.5 12 3.5z",
            fills =
                "M6.8 11a1 1 0 1 0 2 0a1 1 0 1 0 -2 0M9.5 7.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0" +
                    "M14 7.8a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        )

    /** Four modules, one of them set apart: the Plugins screen. */
    val Plugins =
        pathIcon(
            name = "plugins",
            strokes = "M4 4.5h6v6H4zM4 14h6v6H4zM14 14h6v6h-6zM17 3.5v7M13.5 7h7",
        )

    /** Canon round 4 `file`: the one backup file. */
    val Edit = pathIcon(name = "edit", strokes = "M4.5 19.5l1-4.2L16 4.8l3.2 3.2L8.7 18.5zM13.8 7l3.2 3.2")

    val More = pathIcon(name = "more", strokes = "M12 5v.01M12 12v.01M12 19v.01")

    val File = pathIcon(name = "file", strokes = "M6 3.5h8l4.5 4.5v12.5H6zM14 3.5V8h4.5")

    val Info =
        pathIcon(
            name = "info",
            strokes = "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0M12 11v5.5",
            fills = "M11 7.8a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        )

    val Vibrate =
        pathIcon(name = "vibrate", strokes = "M10 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM4.5 9v6M19.5 9v6")

    val Lock = pathIcon(name = "lock", strokes = "M6 10.5h12v9.5H6zM8.5 10.5V7.5a3.5 3.5 0 0 1 7 0v3M12 14.5v2")

    val Steps = pathIcon(name = "steps", strokes = "M3.5 19.5h4.5v-4.5h4.5v-4.5h4.5V6h3.5")

    /** Two posts and a beam: a gate, bollards or another barrier on the way. */
    val Barrier = pathIcon(name = "barrier", strokes = "M5 6v14M19 6v14M5 9h14M5 14h14M9 14l3-5M14 14l3-5")

    /** Canon round 8 `upload`. */
    val Upload = pathIcon(name = "upload", strokes = "M12 15.5v-11M7 9l5-5 5 5M5 20h14")

    /** Canon round 4 `history`: back to the earlier settings. */
    val History =
        pathIcon(name = "history", strokes = "M4.5 12a7.5 7.5 0 1 0 2.2-5.3M4.5 4.5v4h4M12 8v4.2l2.8 1.8")

    val Bell =
        icon("bell") {
            stroked {
                moveTo(6f, 16f)
                lineTo(6f, 11f)
                arcTo(6f, 6f, 0f, false, true, 18f, 11f)
                lineTo(18f, 16f)
                lineTo(19.5f, 18f)
                lineTo(4.5f, 18f)
                close()
                moveTo(10f, 20.5f)
                arcTo(2f, 2f, 0f, false, true, 14f, 20.5f)
            }
        }

    val Crossing =
        icon("crossing") {
            stroked {
                moveTo(5f, 5f)
                lineTo(19f, 19f)
                moveTo(19f, 5f)
                lineTo(5f, 19f)
                moveTo(12f, 15f)
                lineTo(12f, 21f)
            }
        }

    val Tunnel =
        icon("tunnel") {
            stroked {
                moveTo(3f, 20f)
                lineTo(3f, 12f)
                arcTo(9f, 9f, 0f, false, true, 21f, 12f)
                lineTo(21f, 20f)
                moveTo(7f, 20f)
                lineTo(7f, 13f)
                arcTo(5f, 5f, 0f, false, true, 17f, 13f)
                lineTo(17f, 20f)
                moveTo(2f, 20f)
                lineTo(22f, 20f)
            }
        }

    val Warning =
        icon("warning") {
            stroked {
                moveTo(12f, 3.5f)
                lineTo(21.5f, 20f)
                lineTo(2.5f, 20f)
                close()
            }
            stroked {
                moveTo(12f, 10f)
                lineTo(12f, 14.5f)
            }
            filled { circle(12f, 17.2f, 0.7f) }
        }

    val Drop =
        icon("drop") {
            stroked {
                moveTo(12f, 3.5f)
                curveTo(12f, 3.5f, 6f, 10.1f, 6f, 14f)
                arcTo(6f, 6f, 0f, false, false, 18f, 14f)
                curveTo(18f, 10.1f, 12f, 3.5f, 12f, 3.5f)
                close()
            }
        }

    val Reroute =
        icon("reroute") {
            stroked {
                moveTo(5f, 19f)
                lineTo(5f, 9f)
                arcTo(4f, 4f, 0f, false, true, 9f, 5f)
                lineTo(18f, 5f)
                moveTo(15f, 2f)
                lineTo(18f, 5f)
                lineTo(15f, 8f)
                moveTo(19f, 15f)
                lineTo(19f, 19f)
                lineTo(15f, 19f)
            }
        }

    val SignalOff =
        icon("signal_off") {
            stroked { circle(12f, 12f, 3f) }
            stroked {
                moveTo(12f, 2f)
                lineTo(12f, 5f)
                moveTo(12f, 19f)
                lineTo(12f, 22f)
                moveTo(2f, 12f)
                lineTo(5f, 12f)
                moveTo(19f, 12f)
                lineTo(22f, 12f)
                moveTo(4f, 4f)
                lineTo(20f, 20f)
            }
        }

    val Contours =
        icon("contours") {
            stroked {
                moveTo(3f, 17f)
                curveTo(6f, 13f, 9f, 16f, 12f, 13f)
                curveTo(15f, 10f, 18f, 12f, 21f, 9f)
                moveTo(3f, 21f)
                curveTo(6f, 18f, 9f, 20f, 12f, 18f)
                curveTo(15f, 16f, 18f, 16f, 21f, 14f)
                moveTo(3f, 12.5f)
                curveTo(6f, 7.5f, 9f, 10.5f, 12f, 7f)
                curveTo(15f, 3.5f, 18f, 5f, 21f, 3f)
            }
        }

    val Street =
        icon("street") {
            stroked {
                moveTo(7f, 21f)
                lineTo(10f, 3f)
                moveTo(17f, 21f)
                lineTo(14f, 3f)
                moveTo(12f, 6f)
                lineTo(12f, 8f)
                moveTo(12f, 11f)
                lineTo(12f, 13f)
                moveTo(12f, 16f)
                lineTo(12f, 18f)
            }
        }

    val Pharmacy =
        icon("pharmacy") {
            stroked {
                moveTo(8f, 4f)
                lineTo(16f, 4f)
                arcTo(4f, 4f, 0f, false, true, 20f, 8f)
                lineTo(20f, 16f)
                arcTo(4f, 4f, 0f, false, true, 16f, 20f)
                lineTo(8f, 20f)
                arcTo(4f, 4f, 0f, false, true, 4f, 16f)
                lineTo(4f, 8f)
                arcTo(4f, 4f, 0f, false, true, 8f, 4f)
                close()
            }
            stroked {
                moveTo(12f, 8f)
                lineTo(12f, 16f)
                moveTo(8f, 12f)
                lineTo(16f, 12f)
            }
        }

    val Coffee =
        icon("coffee") {
            stroked {
                moveTo(5f, 9f)
                lineTo(16f, 9f)
                lineTo(16f, 14f)
                arcTo(5f, 5f, 0f, false, true, 11f, 19f)
                lineTo(10f, 19f)
                arcTo(5f, 5f, 0f, false, true, 5f, 14f)
                close()
            }
            stroked {
                moveTo(16f, 10.5f)
                lineTo(17.5f, 10.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 17.5f, 15.5f)
                lineTo(16f, 15.5f)
                moveTo(8.5f, 3.5f)
                lineTo(8.5f, 6f)
                moveTo(12f, 3.5f)
                lineTo(12f, 6f)
            }
        }

    val Tree =
        icon("tree") {
            stroked {
                moveTo(12f, 3f)
                lineTo(6f, 12f)
                lineTo(9.5f, 12f)
                lineTo(6f, 17f)
                lineTo(18f, 17f)
                lineTo(14.5f, 12f)
                lineTo(18f, 12f)
                close()
                moveTo(12f, 17f)
                lineTo(12f, 21f)
            }
        }

    val Clock =
        icon("clock") {
            stroked { circle(12f, 12f, 8.5f) }
            stroked {
                moveTo(12f, 7.5f)
                lineTo(12f, 12f)
                lineTo(15f, 14f)
            }
        }

    val Globe =
        icon("globe") {
            stroked { circle(12f, 12f, 8.5f) }
            stroked {
                moveTo(3.5f, 12f)
                lineTo(20.5f, 12f)
                moveTo(12f, 3.5f)
                curveTo(14.6f, 5.9f, 15.8f, 8.7f, 15.8f, 12f)
                curveTo(15.8f, 15.3f, 14.6f, 18.1f, 12f, 20.5f)
                curveTo(9.4f, 18.1f, 8.2f, 15.3f, 8.2f, 12f)
                curveTo(8.2f, 8.7f, 9.4f, 5.9f, 12f, 3.5f)
                close()
            }
        }

    val Pin =
        icon("pin") {
            stroked {
                moveTo(12f, 21f)
                curveTo(12f, 21f, 5.5f, 14.8f, 5.5f, 10f)
                arcTo(6.5f, 6.5f, 0f, false, true, 18.5f, 10f)
                curveTo(18.5f, 14.8f, 12f, 21f, 12f, 21f)
                close()
            }
            stroked { circle(12f, 10f, 2.3f) }
        }

    val Phone =
        icon("phone") {
            stroked {
                moveTo(6.5f, 3.5f)
                horizontalLineToRelative(3f)
                lineToRelative(1.5f, 4.5f)
                lineToRelative(-2f, 1.5f)
                arcToRelative(11f, 11f, 0f, false, false, 5.5f, 5.5f)
                lineToRelative(1.5f, -2f)
                lineToRelative(4.5f, 1.5f)
                verticalLineToRelative(3f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                arcTo(16f, 16f, 0f, false, true, 4.5f, 5.5f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                close()
            }
        }

    val Mail =
        icon("mail") {
            stroked {
                moveTo(4f, 6f)
                lineTo(20f, 6f)
                lineTo(20f, 18.5f)
                lineTo(4f, 18.5f)
                close()
                moveTo(4f, 7f)
                lineTo(12f, 13f)
                lineTo(20f, 7f)
            }
        }

    val Wheelchair =
        icon("wheelchair") {
            filled { circle(10f, 4.5f, 1.8f) }
            stroked {
                moveTo(10f, 7.5f)
                verticalLineToRelative(6f)
                horizontalLineToRelative(6f)
                lineToRelative(2.5f, 5f)
                moveTo(10f, 10.5f)
                horizontalLineToRelative(5f)
                moveTo(7f, 11.5f)
                arcToRelative(5.5f, 5.5f, 0f, true, false, 7.7f, 6.5f)
            }
        }

    val Tag =
        icon("tag") {
            stroked {
                moveTo(3.5f, 12.5f)
                verticalLineToRelative(-8f)
                horizontalLineToRelative(8f)
                lineToRelative(9f, 9f)
                lineToRelative(-8f, 8f)
                close()
            }
            stroked { circle(8f, 9f, 1.4f) }
        }

    val Copy =
        icon("copy") {
            stroked {
                moveTo(10.5f, 8.5f)
                horizontalLineToRelative(7f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                verticalLineToRelative(7f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                horizontalLineToRelative(-7f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                verticalLineToRelative(-7f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                close()
                moveTo(15.5f, 8.5f)
                verticalLineToRelative(-2f)
                arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
                horizontalLineToRelative(-7f)
                arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
                verticalLineToRelative(7f)
                arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
                horizontalLineToRelative(2f)
            }
        }

    val Tilt3d =
        icon("tilt3d") {
            stroked {
                moveTo(4f, 18f)
                lineTo(9f, 6f)
                lineTo(15f, 6f)
                lineTo(20f, 18f)
                close()
            }
            stroked {
                moveTo(6.5f, 12f)
                lineTo(17.5f, 12f)
            }
        }

    val Plus =
        icon("plus") {
            stroked {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    val Minus =
        icon("minus") {
            stroked {
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }

    val Compass =
        icon("compass") {
            filled {
                moveTo(12f, 2.8f)
                lineTo(16f, 12f)
                lineTo(8f, 12f)
                close()
            }
            path(fill = SolidColor(Color.White.copy(alpha = DIM_ALPHA))) {
                moveTo(12f, 21.2f)
                lineTo(8f, 12f)
                lineTo(16f, 12f)
                close()
            }
        }

    val Star =
        icon("star") {
            stroked {
                moveTo(12f, 3.5f)
                lineTo(14.6f, 8.9f)
                lineTo(20.5f, 9.7f)
                lineTo(16.2f, 13.8f)
                lineTo(17.2f, 19.6f)
                lineTo(12f, 16.9f)
                lineTo(6.8f, 19.6f)
                lineTo(7.8f, 13.8f)
                lineTo(3.5f, 9.7f)
                lineTo(9.4f, 8.9f)
                close()
            }
        }

    /** Home, traced from round 9 `k-half` (round9/_build/ui.py `home`). */
    val Home =
        icon("home") {
            stroked {
                moveTo(4f, 11f)
                lineTo(12f, 4f)
                lineTo(20f, 11f)
                lineTo(20f, 20f)
                lineTo(14.5f, 20f)
                lineTo(14.5f, 14.5f)
                lineTo(9.5f, 14.5f)
                lineTo(9.5f, 20f)
                lineTo(4f, 20f)
                close()
            }
        }

    val Route =
        icon("route") {
            stroked {
                circle(6f, 18f, 2.2f)
                circle(18f, 6f, 2.2f)
            }
            stroked {
                moveTo(8.2f, 18f)
                lineTo(15f, 18f)
                arcTo(3.5f, 3.5f, 0f, false, true, 15f, 11f)
                lineTo(9f, 11f)
                arcTo(3.5f, 3.5f, 0f, false, false, 9f, 4f)
                lineTo(15.8f, 4f)
            }
        }

    val Track =
        icon("track") {
            stroked {
                moveTo(4f, 18f)
                curveTo(7f, 18f, 7f, 13f, 10f, 13f)
                curveTo(13f, 13f, 13f, 17f, 16f, 17f)
                curveTo(18f, 17f, 18f, 8f, 20f, 6f)
            }
            stroked { circle(4f, 18f, 1.6f) }
        }

    // The list screens' icons, traced from round 8 `x-saved` and `x-tracks`
    // (round4/_build/r4base.py:20 and round8/_build/s_cleanup8.py:20).
    val Eye =
        icon("eye") {
            stroked {
                moveTo(2.5f, 12f)
                curveTo(2.5f, 12f, 6f, 5.5f, 12f, 5.5f)
                curveTo(18f, 5.5f, 21.5f, 12f, 21.5f, 12f)
                curveTo(21.5f, 12f, 18f, 18.5f, 12f, 18.5f)
                curveTo(6f, 18.5f, 2.5f, 12f, 2.5f, 12f)
                close()
            }
            stroked { circle(12f, 12f, 2.8f) }
        }

    val EyeOff =
        icon("eye_off") {
            stroked {
                moveTo(4f, 4f)
                lineTo(20f, 20f)
                moveTo(9.8f, 6f)
                arcTo(10f, 10f, 0f, false, true, 12f, 5.5f)
                curveTo(18f, 5.5f, 21.5f, 12f, 21.5f, 12f)
                arcTo(17f, 17f, 0f, false, true, 18.9f, 15.4f)
                moveTo(6.4f, 7.6f)
                arcTo(17f, 17f, 0f, false, false, 2.5f, 12f)
                curveTo(2.5f, 12f, 6f, 18.5f, 12f, 18.5f)
                arcTo(9.6f, 9.6f, 0f, false, false, 16.4f, 17.4f)
            }
        }

    val MapFolded =
        icon("map") {
            stroked {
                moveTo(9f, 4.5f)
                lineTo(3.5f, 6.5f)
                lineTo(3.5f, 19.5f)
                lineTo(9f, 17.5f)
                lineTo(15f, 19.5f)
                lineTo(20.5f, 17.5f)
                lineTo(20.5f, 4.5f)
                lineTo(15f, 6.5f)
                close()
                moveTo(9f, 4.5f)
                lineTo(9f, 17.5f)
                moveTo(15f, 6.5f)
                lineTo(15f, 19.5f)
            }
        }

    /** Two stacked sheets: the prototypes' `layers` glyph (round 9 `r3.py` map button). */
    val Layers =
        icon("layers") {
            stroked {
                moveTo(12f, 3.5f)
                lineTo(2.5f, 8.5f)
                lineTo(12f, 13.5f)
                lineTo(21.5f, 8.5f)
                close()
                moveTo(2.5f, 13f)
                lineTo(12f, 18f)
                lineTo(21.5f, 13f)
            }
        }

    val Sort =
        icon("sort") {
            stroked {
                moveTo(7f, 5f)
                lineTo(7f, 19f)
                lineTo(4f, 16f)
                moveTo(7f, 19f)
                lineTo(10f, 16f)
                moveTo(13f, 6f)
                lineTo(20f, 6f)
                moveTo(13f, 11f)
                lineTo(18f, 11f)
                moveTo(13f, 16f)
                lineTo(16f, 16f)
            }
        }

    val Folder =
        icon("folder") {
            stroked {
                moveTo(3.5f, 6.5f)
                arcTo(2f, 2f, 0f, false, true, 5.5f, 4.5f)
                lineTo(9.5f, 4.5f)
                lineTo(11.5f, 7f)
                lineTo(18.5f, 7f)
                arcTo(2f, 2f, 0f, false, true, 20.5f, 9f)
                lineTo(20.5f, 18f)
                arcTo(2f, 2f, 0f, false, true, 18.5f, 20f)
                lineTo(5.5f, 20f)
                arcTo(2f, 2f, 0f, false, true, 3.5f, 18f)
                close()
            }
        }

    // The guidance card's manoeuvre arrows. The four first kinds are traced
    // from `turn_arrow` in round5/_build/ui.py:108; the rest use the same
    // 64 px grid, stroked shaft and filled triangular head for the other
    // values NavigationTurnArrow can emit.
    val TurnStraight =
        turnArrow("turn_straight") {
            stroked(TURN_STROKE) {
                moveTo(32f, 58f)
                lineTo(32f, 18f)
            }
            filled {
                moveTo(32f, 6f)
                lineTo(20f, 20f)
                lineTo(44f, 20f)
                close()
            }
        }

    val TurnSlightRight =
        turnArrow("turn_slight_right") {
            stroked(TURN_STROKE) {
                moveTo(28f, 58f)
                lineTo(28f, 36f)
                lineTo(42f, 20f)
            }
            filled {
                moveTo(50f, 10f)
                lineTo(36f, 14f)
                lineTo(46f, 23f)
                close()
            }
        }

    val TurnSlightLeft =
        turnArrow("turn_slight_left") {
            stroked(TURN_STROKE) {
                moveTo(36f, 58f)
                lineTo(36f, 36f)
                lineTo(22f, 20f)
            }
            filled {
                moveTo(14f, 10f)
                lineTo(28f, 14f)
                lineTo(18f, 23f)
                close()
            }
        }

    val TurnRight =
        turnArrow("turn_right") {
            stroked(TURN_STROKE) {
                moveTo(26f, 58f)
                lineTo(26f, 31f)
                arcTo(9f, 9f, 0f, false, true, 35f, 22f)
                lineTo(47f, 22f)
            }
            filled {
                moveTo(56f, 22f)
                lineTo(45f, 12f)
                lineTo(45f, 32f)
                close()
            }
        }

    val TurnLeft =
        turnArrow("turn_left") {
            stroked(TURN_STROKE) {
                moveTo(38f, 58f)
                lineTo(38f, 31f)
                arcTo(9f, 9f, 0f, false, false, 29f, 22f)
                lineTo(17f, 22f)
            }
            filled {
                moveTo(8f, 22f)
                lineTo(19f, 12f)
                lineTo(19f, 32f)
                close()
            }
        }

    val TurnSharpRight =
        turnArrow("turn_sharp_right") {
            stroked(TURN_STROKE) {
                moveTo(26f, 58f)
                lineTo(26f, 38f)
                arcTo(9f, 9f, 0f, false, true, 35f, 29f)
                lineTo(48f, 29f)
            }
            filled {
                moveTo(60f, 29f)
                lineTo(48f, 18f)
                lineTo(48f, 40f)
                close()
            }
        }

    val TurnSharpLeft =
        turnArrow("turn_sharp_left") {
            stroked(TURN_STROKE) {
                moveTo(38f, 58f)
                lineTo(38f, 38f)
                arcTo(9f, 9f, 0f, false, false, 29f, 29f)
                lineTo(16f, 29f)
            }
            filled {
                moveTo(4f, 29f)
                lineTo(16f, 18f)
                lineTo(16f, 40f)
                close()
            }
        }

    val TurnUturn =
        turnArrow("turn_uturn") {
            stroked(TURN_STROKE) {
                moveTo(44f, 58f)
                lineTo(44f, 30f)
                arcTo(12f, 12f, 0f, false, false, 20f, 30f)
                lineTo(20f, 43f)
            }
            filled {
                moveTo(20f, 56f)
                lineTo(8f, 42f)
                lineTo(32f, 42f)
                close()
            }
        }

    val TurnRoundabout =
        turnArrow("turn_roundabout") {
            stroked(TURN_STROKE) {
                moveTo(32f, 58f)
                lineTo(32f, 48f)
            }
            stroked(TURN_STROKE) {
                moveTo(48f, 32f)
                arcTo(16f, 16f, 0f, true, false, 16f, 32f)
                arcTo(16f, 16f, 0f, true, false, 48f, 32f)
            }
            filled {
                moveTo(56f, 32f)
                lineTo(44f, 24f)
                lineTo(44f, 40f)
                close()
            }
        }

    val TurnArrive =
        turnArrow("turn_arrive") {
            stroked(TURN_STROKE) {
                moveTo(18f, 58f)
                lineTo(18f, 10f)
            }
            filled {
                moveTo(18f, 10f)
                lineTo(50f, 10f)
                lineTo(41f, 21f)
                lineTo(50f, 32f)
                lineTo(18f, 32f)
                close()
            }
        }

    val TurnReroute =
        turnArrow("turn_reroute") {
            stroked(TURN_STROKE) {
                moveTo(14f, 51f)
                lineTo(14f, 24f)
                arcTo(11f, 11f, 0f, false, true, 25f, 13f)
                lineTo(49f, 13f)
                moveTo(40f, 5f)
                lineTo(52f, 13f)
                lineTo(40f, 21f)
                moveTo(51f, 40f)
                lineTo(51f, 51f)
                lineTo(40f, 51f)
            }
        }

    val TurnPause =
        turnArrow("turn_pause") {
            stroked(TURN_STROKE) {
                moveTo(24f, 14f)
                lineTo(24f, 50f)
                moveTo(40f, 14f)
                lineTo(40f, 50f)
            }
        }
}

/** The drawn icon for every [NavigationTurnArrow] the app can emit. */
fun turnArrowIcon(arrow: NavigationTurnArrow): ImageVector =
    when (arrow) {
        NavigationTurnArrow.Straight -> ShellIcons.TurnStraight
        NavigationTurnArrow.SlightLeft -> ShellIcons.TurnSlightLeft
        NavigationTurnArrow.Left -> ShellIcons.TurnLeft
        NavigationTurnArrow.SharpLeft -> ShellIcons.TurnSharpLeft
        NavigationTurnArrow.Uturn -> ShellIcons.TurnUturn
        NavigationTurnArrow.SlightRight -> ShellIcons.TurnSlightRight
        NavigationTurnArrow.Right -> ShellIcons.TurnRight
        NavigationTurnArrow.SharpRight -> ShellIcons.TurnSharpRight
        NavigationTurnArrow.Roundabout -> ShellIcons.TurnRoundabout
        NavigationTurnArrow.Arrive -> ShellIcons.TurnArrive
        NavigationTurnArrow.Reroute -> ShellIcons.TurnReroute
        NavigationTurnArrow.Pause -> ShellIcons.TurnPause
    }

/** Tints a decorative shell icon and keeps it out of the spoken tree. */
@Composable
fun ShellIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Image(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier.clearAndSetSemantics {},
        colorFilter = ColorFilter.tint(tint),
    )
}

private val FILL = SolidColor(Color.White)
private const val ICON_STROKE = 2f
private const val GPS_RING_RADIUS = 7.5f
private const val GPS_RING_DASHES = 9
private const val FULL_TURN_RAD = (2 * PI).toFloat()
private const val TURN_STROKE = 7f
private const val DIM_ALPHA = 0.45f
private const val ICON_SIZE_DP = 24
private const val TURN_SIZE_DP = 64

private fun icon(
    name: String,
    size: Dp = ICON_SIZE_DP.dp,
    build: ImageVector.Builder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = size,
            defaultHeight = size,
            viewportWidth = ICON_SIZE_DP.toFloat(),
            viewportHeight = ICON_SIZE_DP.toFloat(),
        ).apply(build)
        .build()

/** An icon copied from the canon's SVG path data on the same 24 px grid. */
private fun pathIcon(
    name: String,
    strokes: String,
    fills: String = "",
): ImageVector =
    icon(name) {
        addPath(
            pathData = addPathNodes(strokes),
            stroke = FILL,
            strokeLineWidth = ICON_STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        if (fills.isNotEmpty()) {
            addPath(pathData = addPathNodes(fills), fill = FILL)
        }
    }

private fun turnArrow(
    name: String,
    build: ImageVector.Builder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = TURN_SIZE_DP.dp,
            defaultHeight = TURN_SIZE_DP.dp,
            viewportWidth = TURN_SIZE_DP.toFloat(),
            viewportHeight = TURN_SIZE_DP.toFloat(),
        ).apply(build)
        .build()

private fun ImageVector.Builder.filled(block: PathBuilder.() -> Unit) {
    path(fill = FILL) { block() }
}

private fun ImageVector.Builder.stroked(
    width: Float = ICON_STROKE,
    block: PathBuilder.() -> Unit,
) {
    path(
        stroke = FILL,
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) { block() }
}

/** A ring of [dashes] equal arcs with equal gaps, starting at the top. */
private fun PathBuilder.dashedCircle(
    cx: Float,
    cy: Float,
    r: Float,
    dashes: Int,
) {
    val step = FULL_TURN_RAD / dashes
    repeat(dashes) { index ->
        val start = index * step
        val end = start + step / 2
        moveTo(cx + r * sin(start), cy - r * cos(start))
        arcTo(r, r, 0f, false, true, cx + r * sin(end), cy - r * cos(end))
    }
}

private fun PathBuilder.circle(
    cx: Float,
    cy: Float,
    r: Float,
) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, true, true, cx + r, cy)
    arcTo(r, r, 0f, true, true, cx - r, cy)
}
