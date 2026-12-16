package nl.r1a.grassmaps.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.regions.AutoUpdateNotice
import nl.r1a.grassmaps.regions.AutoUpdateNotifier

/** The resource keys the map-update notice and its channel draw, resolved by the notifier. */
internal object MapUpdateNotificationStrings {
    const val INSTALLED = "map_update_installed"
    const val WAITING = "map_update_waiting"
    const val APPLIES_AT_NEXT_START = "map_update_applies_at_next_start"
    const val CHANNEL_NAME = "map_update_channel_name"
    const val CHANNEL_DESCRIPTION = "map_update_channel_description"
}

/** The map_updates channel id. One id for every language, so its name can follow the in-app language. */
internal const val MAP_UPDATE_CHANNEL_ID = "map_updates"

/**
 * The notice title for [notice] in the language [strings] carries. A withdrawn
 * notice has no title: the caller cancels the notification instead.
 */
internal fun autoUpdateTitle(
    notice: AutoUpdateNotice,
    strings: Strings,
): String =
    when (notice) {
        is AutoUpdateNotice.Installed -> {
            strings.resolveQuantity(
                MapUpdateNotificationStrings.INSTALLED,
                notice.maps,
                listOf(notice.maps.toString()),
            )
        }

        is AutoUpdateNotice.WaitingForWifi -> {
            strings.resolveQuantity(
                MapUpdateNotificationStrings.WAITING,
                notice.maps,
                listOf(notice.maps.toString()),
            )
        }

        AutoUpdateNotice.Withdrawn -> {
            ""
        }
    }

/**
 * Creates the map_updates channel, or renames an existing one in the language
 * [strings] carries. Android keeps the channel's importance and the user's
 * settings when the same id is created again and updates only its name and
 * description, so the localized copy is re-applied at every post.
 */
internal fun ensureMapUpdateChannel(
    manager: NotificationManager,
    strings: Strings,
) {
    val channel =
        NotificationChannel(
            MAP_UPDATE_CHANNEL_ID,
            strings.resolve(MapUpdateNotificationStrings.CHANNEL_NAME),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.resolve(MapUpdateNotificationStrings.CHANNEL_DESCRIPTION)
            setShowBadge(false)
        }
    manager.createNotificationChannel(channel)
}

/**
 * Posts the notice for the monthly map update (T-0508). The text says whether
 * the new maps are installed or wait for Wi-Fi, and that elevation uses them
 * at the next start. On Android 13 and later the post is silently dropped
 * while the user has not granted the notification permission.
 */
class AndroidAutoUpdateNotifier(
    private val context: Context,
    private val strings: Strings,
) : AutoUpdateNotifier {
    override fun notify(notice: AutoUpdateNotice) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (notice is AutoUpdateNotice.Withdrawn) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        ensureMapUpdateChannel(manager, strings)
        val notification =
            Notification
                .Builder(context, MAP_UPDATE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(autoUpdateTitle(notice, strings))
                .setContentText(strings.resolve(MapUpdateNotificationStrings.APPLIES_AT_NEXT_START))
                .setContentIntent(openIntent())
                .setAutoCancel(true)
                .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            Log.w(TAG, "map-update-notice-refused reason=permission")
        }
    }

    private fun openIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, OPEN_REQUEST, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val TAG = "AutoUpdate"
        const val NOTIFICATION_ID = 4508
        const val OPEN_REQUEST = 3
    }
}
