package nl.r1a.grassmaps.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings

/**
 * The result of one foreground-start attempt. A refused start is a value, so
 * the service ends the session instead of taking the process down.
 */
internal enum class ForegroundStartResult {
    Started,
    PermissionRefused,
    NotAllowedRefused,
}

/**
 * Runs one foreground start and turns the two refusals Android reports into a
 * [ForegroundStartResult].
 *
 * `ForegroundServiceStartNotAllowedException` (API 31+) is an
 * [IllegalStateException], so the second catch covers a start the system
 * refuses because the app is in the background without naming a class that a
 * device below 31 cannot resolve. The log line keeps the concrete class name
 * for the record.
 */
internal fun foregroundStartResult(
    start: () -> Unit,
    log: (String) -> Unit,
    logPrefix: String = "navigation-service",
): ForegroundStartResult =
    try {
        start()
        ForegroundStartResult.Started
    } catch (error: SecurityException) {
        log("$logPrefix-refused reason=permission")
        ForegroundStartResult.PermissionRefused
    } catch (error: IllegalStateException) {
        log("$logPrefix-refused reason=not-allowed detail=${error.javaClass.simpleName}")
        ForegroundStartResult.NotAllowedRefused
    }

/**
 * Whether a refused foreground start must end the session. A refusal for the
 * missing location permission ends it only when the session reads the real
 * location: a debug replay needs no permission, so its session keeps running
 * without the service instead of vanishing right after Start.
 */
internal fun endsSessionOnRefusal(
    result: ForegroundStartResult,
    locationPermissionRequired: Boolean,
): Boolean =
    when (result) {
        ForegroundStartResult.Started -> false
        ForegroundStartResult.NotAllowedRefused -> true
        ForegroundStartResult.PermissionRefused -> locationPermissionRequired
    }

/**
 * The notification's small icon: the app's own monochrome navigation arrow.
 * The platform `ic_menu_mylocation` stand-in is not monochrome-safe across
 * OEMs, and a platform glyph looks foreign in the status bar. The id goes
 * through this seam because a [Notification] cannot be built without the
 * platform, so the JVM test asserts the id the service passes.
 */
internal fun navigationNotificationSmallIcon(): Int = R.drawable.ic_nav_notification

/**
 * The location foreground service that keeps guidance alive while the app is
 * not in the foreground.
 *
 * It exists only while a navigation session does. [NavigationController] starts
 * it before the session begins and stops it when the session ends, and the
 * service itself starts nothing: it renders [NavigationController.state] into
 * one ongoing notification and forwards the notification's pause, resume and
 * stop actions to the controller.
 *
 * The service type is `location`, and the manifest declares the matching
 * `FOREGROUND_SERVICE_LOCATION` permission. The app never asks for a background
 * location permission: a running location foreground service counts as the app
 * being in use, so the while-in-use permission covers collection while the
 * activity is gone (user decision Q10, 2026-11-08).
 *
 * `START_NOT_STICKY`: after a process death there is no session to resume, and
 * a restarted service without a route would only hold location for nothing.
 * The notification is public and ongoing so the next turn survives the lock
 * screen.
 */
class NavigationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: NavigationController
    private lateinit var strings: Strings
    private lateinit var notices: NavigationNoticeHost
    private var unitSystem: UnitSystem = UnitSystem.Metric
    private var foregroundStarted = false
    private var lastLoggedContent: String? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as GrassMapsApplication).container
        controller = container.navigation
        strings = container.strings
        notices = container.navigationStartNotices
        createChannel()
        scope.launch {
            controller.state.collect { state -> showState(state) }
        }
        // A language change redraws the notification at once, also while paused.
        scope.launch {
            (application as GrassMapsApplication).mutableStrings.active.collect { showState(controller.state.value) }
        }
        // UnitSettings reads its file when it is constructed, so it is resolved
        // off Main. A unit change redraws the same notification instead of
        // waiting for the next fix, so the lock screen follows the setting at
        // once.
        scope.launch {
            val settings = withContext(Dispatchers.IO) { container.unitSettings }
            settings.units.collect { units ->
                unitSystem = units
                showState(controller.state.value)
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForegroundFor(controller.state.value)
                if (startGate.reached()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    stopIfStranded()
                }
            }

            ACTION_PAUSE -> {
                controller.pause()
                showState(controller.state.value)
            }

            ACTION_RESUME -> {
                controller.resume()
                showState(controller.state.value)
            }

            ACTION_STOP -> {
                controller.stop()
                controller.dismiss()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            else -> {
                if (!controller.isActive) {
                    stopSelf(startId)
                } else {
                    startForegroundFor(controller.state.value)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /**
     * A start that finds no session shortly after it is a stray start - a
     * duplicate delivered after a stop, or a service started without a route -
     * and must not hold location or the notification forever.
     */
    private fun stopIfStranded() {
        if (controller.isActive) {
            return
        }
        scope.launch {
            delay(STRANDED_START_TIMEOUT_MILLIS)
            if (!controller.isActive) {
                Log.w(TAG, "navigation-service-stopped reason=no-session")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun showState(state: NavigationState) {
        if (state.phase == NavigationPhase.Idle || state.phase == NavigationPhase.Stopped) {
            // The controller is ending or has ended the session and stops the
            // service in the same turn; the last notification stays until then.
            return
        }
        val notification = notificationFor(state)
        logContent(state)
        if (!foregroundStarted) {
            startForegroundFor(state)
            return
        }
        notificationManager()?.notify(NOTIFICATION_ID, notification)
    }

    private fun startForegroundFor(state: NavigationState) {
        if (!startForegroundSafely(notificationFor(state))) {
            return
        }
        foregroundStarted = true
    }

    /**
     * Starts the location type the manifest declares. Android 14 and later
     * refuse a location foreground service without the location permission, so
     * a revocation between the controller's check and this call is caught and
     * ends the session instead of crashing. Android 12 and later can also
     * refuse the start because the app is in the background; that is the same
     * [ForegroundStartResult.NotAllowedRefused] path.
     */
    private fun startForegroundSafely(notification: Notification): Boolean {
        val result =
            foregroundStartResult(
                start = {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                },
                log = { message -> Log.w(TAG, message) },
            )
        if (result == ForegroundStartResult.Started) {
            Log.i(TAG, "navigation-service-start type=location")
            return true
        }
        val permissionRequired = controller.locationPermissionRequired()
        navigationRefusalNotice(result, permissionRequired)?.let { notice ->
            // A backgrounded app has no activity to show the message, so post
            // a notification with the same settings action instead.
            if (!notices.publish(notice)) {
                postPermissionNotice()
            }
        }
        if (endsSessionOnRefusal(result, permissionRequired)) {
            controller.stop()
        }
        stopSelf()
        return false
    }

    /**
     * The no-activity fallback (T-0639). One tap opens Android's app-details
     * screen; the app never requests the permission again or changes its state.
     */
    private fun postPermissionNotice() {
        val manager = notificationManager() ?: return
        val pending = permissionSettingsPendingIntent()
        val notification =
            Notification
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(navigationNotificationSmallIcon())
                .setContentTitle(strings.resolve("nav_permission_notice_title"))
                .setContentText(strings.resolve("nav_permission_required_message"))
                .setContentIntent(pending)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .addAction(
                    Notification.Action
                        .Builder(
                            Icon.createWithResource(this, navigationNotificationSmallIcon()),
                            strings.resolve("nav_permission_open_settings"),
                            pending,
                        ).build(),
                ).build()
        manager.notify(PERMISSION_NOTICE_NOTIFICATION_ID, notification)
    }

    private fun permissionSettingsPendingIntent(): PendingIntent {
        val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse(permissionSettingsData(packageName)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            this,
            PERMISSION_NOTICE_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationFor(state: NavigationState): Notification {
        val content = navigationNotificationContent(state, strings, unitSystem)
        val builder =
            Notification
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(navigationNotificationSmallIcon())
                .setContentTitle(content.title)
                .setContentIntent(openIntent())
                .setCategory(Notification.CATEGORY_NAVIGATION)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
        content.text?.let { builder.setContentText(it) }
        for (action in navigationNotificationActions(state.phase)) {
            when (action) {
                NavigationNotificationAction.Pause -> {
                    builder.addAction(
                        action(
                            icon = android.R.drawable.ic_media_pause,
                            title = strings.resolve(navigationActionTitleKey(action)),
                            action = ACTION_PAUSE,
                            requestCode = PAUSE_ACTION_REQUEST,
                        ),
                    )
                }

                NavigationNotificationAction.Resume -> {
                    builder.addAction(
                        action(
                            icon = android.R.drawable.ic_media_play,
                            title = strings.resolve(navigationActionTitleKey(action)),
                            action = ACTION_RESUME,
                            requestCode = PAUSE_ACTION_REQUEST,
                        ),
                    )
                }

                NavigationNotificationAction.Stop -> {
                    builder.addAction(
                        action(
                            icon = android.R.drawable.ic_menu_close_clear_cancel,
                            title = strings.resolve(navigationActionTitleKey(action)),
                            action = ACTION_STOP,
                            requestCode = STOP_ACTION_REQUEST,
                        ),
                    )
                }
            }
        }
        return builder.build()
    }

    private fun action(
        icon: Int,
        title: String,
        action: String,
        requestCode: Int,
    ): Notification.Action {
        val intent = Intent(this, NavigationService::class.java).setAction(action)
        return Notification.Action
            .Builder(
                Icon.createWithResource(this, icon),
                title,
                PendingIntent.getService(
                    this,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            ).build()
    }

    private fun openIntent(): PendingIntent {
        val intent =
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            OPEN_ACTION_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel() {
        val manager = notificationManager() ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) {
            return
        }
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.nav_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.nav_notification_channel_description)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        manager.createNotificationChannel(channel)
    }

    private fun notificationManager(): NotificationManager? = getSystemService(NotificationManager::class.java)

    /**
     * Logs one line per content change, not per fix. The line carries the turn
     * text and the distance, which is the same evidence the notification shows.
     */
    private fun logContent(state: NavigationState) {
        val content = navigationNotificationContent(state, strings, unitSystem)
        val line =
            "navigation-notification phase=${state.phase} " +
                "title=\"${content.title}\" text=\"${content.text.orEmpty()}\""
        if (line != lastLoggedContent) {
            lastLoggedContent = line
            Log.i(TAG, line)
        }
    }

    companion object {
        internal val startGate = ForegroundStartGate()

        const val ACTION_START: String = "nl.r1a.grassmaps.action.NAVIGATION_START"
        const val ACTION_PAUSE: String = "nl.r1a.grassmaps.action.NAVIGATION_PAUSE"
        const val ACTION_RESUME: String = "nl.r1a.grassmaps.action.NAVIGATION_RESUME"
        const val ACTION_STOP: String = "nl.r1a.grassmaps.action.NAVIGATION_STOP"

        private const val TAG = "GrassMapsNavService"
        private const val CHANNEL_ID = "navigation"
        private const val NOTIFICATION_ID = 1
        private const val PAUSE_ACTION_REQUEST = 1
        private const val STOP_ACTION_REQUEST = 2
        private const val OPEN_ACTION_REQUEST = 3
        private const val PERMISSION_NOTICE_REQUEST = 4
        private const val PERMISSION_NOTICE_NOTIFICATION_ID = 2
        private const val STRANDED_START_TIMEOUT_MILLIS = 5_000L
    }
}
