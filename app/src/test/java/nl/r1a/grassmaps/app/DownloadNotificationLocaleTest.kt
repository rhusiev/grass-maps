package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.regions.AutoUpdateNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.File

/**
 * The download and map-update notifications followed the phone's language
 * under a Ukrainian app (post-v1 priority 2). The titles, the action and the
 * channel copy resolve through the in-app strings and swap with it, the same
 * way the navigation notification buttons do since round 9. The rendered
 * proof with real Android resources is the instrumented locale test.
 */
class DownloadNotificationLocaleTest {
    @Test
    fun theDownloadTitleActionAndChannelFollowTheInAppLanguage() {
        val strings = MutableStrings(CatalogStrings("values", ukrainian = false))

        assertEquals(
            "Downloading 2 maps",
            downloadNotificationTitle(DownloadNotificationContent.Downloading(2, 50), strings),
        )
        assertEquals(
            "Waiting for Wi-Fi · 1 map, 150 MB",
            downloadNotificationTitle(DownloadNotificationContent.WaitingForWifi(1, 150), strings),
        )
        assertEquals("Preparing map download", downloadNotificationTitle(null, strings))
        assertEquals(
            "Download now on mobile data",
            strings.resolve(DownloadNotificationStrings.USE_MOBILE_DATA),
        )
        assertEquals("Map downloads", strings.resolve(DownloadNotificationStrings.CHANNEL_NAME))
        assertEquals(
            "Shows map downloads that run in the background",
            strings.resolve(DownloadNotificationStrings.CHANNEL_DESCRIPTION),
        )

        val ukrainian = CatalogStrings("values-uk", ukrainian = true)
        strings.use(ukrainian)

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
        assertEquals("Завантаження мап", strings.resolve(DownloadNotificationStrings.CHANNEL_NAME))
        assertSame("the service is not told about the change", ukrainian, strings.active.value)
    }

    @Test
    fun theMapUpdateTitleAndChannelFollowTheInAppLanguage() {
        val strings = MutableStrings(CatalogStrings("values", ukrainian = false))

        assertEquals("1 map updated", autoUpdateTitle(AutoUpdateNotice.Installed(1), strings))
        assertEquals("3 maps updated", autoUpdateTitle(AutoUpdateNotice.Installed(3), strings))
        assertEquals(
            "2 map updates wait for Wi-Fi",
            autoUpdateTitle(AutoUpdateNotice.WaitingForWifi(2), strings),
        )
        assertEquals("Map updates", strings.resolve(MapUpdateNotificationStrings.CHANNEL_NAME))

        strings.use(CatalogStrings("values-uk", ukrainian = true))

        assertEquals("Оновлено 1 мапу", autoUpdateTitle(AutoUpdateNotice.Installed(1), strings))
        assertEquals("Оновлено 2 мапи", autoUpdateTitle(AutoUpdateNotice.Installed(2), strings))
        assertEquals(
            "1 оновлення мапи чекає на Wi-Fi",
            autoUpdateTitle(AutoUpdateNotice.WaitingForWifi(1), strings),
        )
        assertEquals(
            "5 оновлень мап чекають на Wi-Fi",
            autoUpdateTitle(AutoUpdateNotice.WaitingForWifi(5), strings),
        )
        assertEquals(
            "Висоти використають нові мапи під час наступного запуску застосунку",
            strings.resolve(MapUpdateNotificationStrings.APPLIES_AT_NEXT_START),
        )
        assertEquals("Оновлення мап", strings.resolve(MapUpdateNotificationStrings.CHANNEL_NAME))
    }

    /**
     * A JVM catalog over the committed XML, with the English and Ukrainian
     * plural categories the assertions use. Real resource plurals are proven
     * by the instrumented test; this catalog proves the swap wiring.
     */
    private class CatalogStrings(
        folder: String,
        private val ukrainian: Boolean,
    ) : Strings {
        private val xml = File("src/main/res/$folder/strings.xml").readText()

        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String {
            val raw = Regex("""<string name="$key">([^<]*)</string>""").find(xml)?.groupValues?.get(1) ?: return key
            return format(raw, arguments)
        }

        override fun resolveQuantity(
            key: String,
            quantity: Int,
            arguments: List<String>,
        ): String {
            val block =
                Regex("""<plurals name="$key">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
                    .find(xml)
                    ?.groupValues
                    ?.get(1) ?: return resolve(key, arguments)
            val items =
                Regex("""<item quantity="(\w+)">([^<]*)</item>""")
                    .findAll(block)
                    .associate { it.groupValues[1] to it.groupValues[2] }
            val raw = items[category(quantity)] ?: items["other"] ?: return key
            return format(raw, arguments)
        }

        override fun contains(key: String): Boolean = "name=\"$key\"" in xml

        private fun category(quantity: Int): String {
            if (!ukrainian) {
                return if (quantity == 1) "one" else "other"
            }
            val mod10 = quantity % 10
            val mod100 = quantity % 100
            return when {
                mod10 == 1 && mod100 != 11 -> "one"
                mod10 in 2..4 && mod100 !in 12..14 -> "few"
                mod10 == 0 || mod10 in 5..9 || mod100 in 11..14 -> "many"
                else -> "other"
            }
        }

        private fun format(
            raw: String,
            arguments: List<String>,
        ): String = arguments.foldIndexed(raw) { index, text, argument -> text.replace("%${index + 1}\$s", argument) }
    }
}
