package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.DownloadTransfer
import nl.r1a.grassmaps.plugin.api.model.DownloadTransferState
import nl.r1a.grassmaps.plugin.api.service.Strings

/** What the download notification shows, before any string is resolved. */
internal sealed interface DownloadNotificationContent {
    /** Transfers are held back for an unmetered network. */
    data class WaitingForWifi(
        val maps: Int,
        val megabytes: Long,
    ) : DownloadNotificationContent

    /** Transfers are queued or arriving. [percent] is null when no size is known. */
    data class Downloading(
        val maps: Int,
        val percent: Int?,
    ) : DownloadNotificationContent
}

private const val BYTES_PER_MEGABYTE = 1_000_000L
private const val PERCENT_SCALE = 100L

/**
 * Chooses the notification text for [transfers], or null when nothing is in
 * flight and the service has to stop. A waiting transfer wins: the user has to
 * act on it, and the "Download now on mobile data" action belongs to it.
 */
internal fun downloadNotificationContent(transfers: List<DownloadTransfer>): DownloadNotificationContent? {
    if (transfers.isEmpty()) {
        return null
    }
    val waiting = transfers.filter { it.state == DownloadTransferState.WAITING_FOR_WIFI }
    if (waiting.isNotEmpty()) {
        val bytes = waiting.sumOf { it.bytesTotal - it.bytesDone.coerceAtMost(it.bytesTotal) }
        return DownloadNotificationContent.WaitingForWifi(
            maps = waiting.size,
            megabytes = (bytes + BYTES_PER_MEGABYTE - 1) / BYTES_PER_MEGABYTE,
        )
    }
    val total = transfers.sumOf { it.bytesTotal }
    val done = transfers.sumOf { it.bytesDone.coerceAtMost(it.bytesTotal) }
    val percent = if (total > 0) (done * PERCENT_SCALE / total).toInt() else null
    return DownloadNotificationContent.Downloading(maps = transfers.size, percent = percent)
}

/** The resource keys the download notification and its channel draw, resolved by the service. */
internal object DownloadNotificationStrings {
    const val STARTING = "download_notification_starting"
    const val WAITING = "download_notification_waiting"
    const val DOWNLOADING = "download_notification_downloading"
    const val USE_MOBILE_DATA = "download_notification_use_mobile_data"
    const val CHANNEL_NAME = "download_notification_channel_name"
    const val CHANNEL_DESCRIPTION = "download_notification_channel_description"
}

/**
 * The notification title for [content] in the language [strings] carries. The
 * service resolves it through the in-app strings: its own resources follow the
 * phone's language instead.
 */
internal fun downloadNotificationTitle(
    content: DownloadNotificationContent?,
    strings: Strings,
): String =
    when (content) {
        is DownloadNotificationContent.WaitingForWifi -> {
            strings.resolveQuantity(
                DownloadNotificationStrings.WAITING,
                content.maps,
                listOf(content.maps.toString(), content.megabytes.toString()),
            )
        }

        is DownloadNotificationContent.Downloading -> {
            strings.resolveQuantity(
                DownloadNotificationStrings.DOWNLOADING,
                content.maps,
                listOf(content.maps.toString()),
            )
        }

        null -> {
            strings.resolve(DownloadNotificationStrings.STARTING)
        }
    }
