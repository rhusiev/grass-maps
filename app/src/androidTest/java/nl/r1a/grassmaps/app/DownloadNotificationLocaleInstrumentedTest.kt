package nl.r1a.grassmaps.app

import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import nl.r1a.grassmaps.core.services.AndroidStrings
import nl.r1a.grassmaps.regions.AutoUpdateNotice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Rendered proof for post-v1 priority 2: the download and map-update
 * notification text and channel names follow the in-app language, with real
 * Android resources. The channel keeps its importance when it is renamed by
 * re-creating the same id in the new language.
 */
@RunWith(AndroidJUnit4::class)
class DownloadNotificationLocaleInstrumentedTest {
    @After
    fun tearDown() {
        val manager = manager()
        manager.deleteNotificationChannel(DOWNLOAD_NOTIFICATION_CHANNEL_ID)
        manager.deleteNotificationChannel(MAP_UPDATE_CHANNEL_ID)
    }

    @Test
    fun theTitlesResolveInTheInAppLanguageWithRealResources() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val strings = MutableStrings(AndroidStrings(target, target.resources))

        assertEquals(
            "Downloading 2 maps",
            downloadNotificationTitle(DownloadNotificationContent.Downloading(2, 50), strings),
        )
        assertEquals(
            "Waiting for Wi-Fi · 2 maps, 150 MB",
            downloadNotificationTitle(DownloadNotificationContent.WaitingForWifi(2, 150), strings),
        )
        assertEquals("Preparing map download", downloadNotificationTitle(null, strings))
        assertEquals("1 map updated", autoUpdateTitle(AutoUpdateNotice.Installed(1), strings))

        val ukrainianContext = localized(target, "uk")
        strings.use(AndroidStrings(ukrainianContext, ukrainianContext.resources))

        assertEquals(
            "Завантажуємо 2 мапи",
            downloadNotificationTitle(DownloadNotificationContent.Downloading(2, 50), strings),
        )
        assertEquals(
            "Завантажуємо 5 мап",
            downloadNotificationTitle(DownloadNotificationContent.Downloading(5, null), strings),
        )
        assertEquals(
            "Чекаємо на Wi-Fi · 1 мапа, 150 МБ",
            downloadNotificationTitle(DownloadNotificationContent.WaitingForWifi(1, 150), strings),
        )
        assertEquals("Готуємо завантаження мапи", downloadNotificationTitle(null, strings))
        assertEquals(
            "Завантажити зараз через мобільні дані",
            strings.resolve(DownloadNotificationStrings.USE_MOBILE_DATA),
        )
        assertEquals("Оновлено 1 мапу", autoUpdateTitle(AutoUpdateNotice.Installed(1), strings))
        assertEquals(
            "5 оновлень мап чекають на Wi-Fi",
            autoUpdateTitle(AutoUpdateNotice.WaitingForWifi(5), strings),
        )
    }

    @Test
    fun renamingAChannelKeepsItsImportance() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = manager()
        val strings = MutableStrings(AndroidStrings(target, target.resources))

        ensureDownloadChannel(manager, strings)
        val created = manager.getNotificationChannel(DOWNLOAD_NOTIFICATION_CHANNEL_ID)
        assertNotNull(created)
        assertEquals("Map downloads", created.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_LOW, created.importance)

        val ukrainianContext = localized(target, "uk")
        strings.use(AndroidStrings(ukrainianContext, ukrainianContext.resources))
        ensureDownloadChannel(manager, strings)

        val renamed = manager.getNotificationChannel(DOWNLOAD_NOTIFICATION_CHANNEL_ID)
        assertNotNull(renamed)
        assertEquals("Завантаження мап", renamed.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_LOW, renamed.importance)
        assertEquals(
            "Показує завантаження мап, що тривають у фоні",
            renamed.description.toString(),
        )

        ensureMapUpdateChannel(manager, strings)
        val updates = manager.getNotificationChannel(MAP_UPDATE_CHANNEL_ID)
        assertNotNull(updates)
        assertEquals("Оновлення мап", updates.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_LOW, updates.importance)
    }

    private fun manager(): NotificationManager =
        InstrumentationRegistry
            .getInstrumentation()
            .targetContext
            .getSystemService(NotificationManager::class.java)

    private fun localized(
        base: Context,
        languageTag: String,
    ): Context {
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(languageTag))
        return base.createConfigurationContext(configuration)
    }
}
