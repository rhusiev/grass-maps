package nl.r1a.grassmaps.plugins.downloads.ui

/** One oblast in both languages of the app. */
internal class OblastName(
    val en: String,
    val uk: String,
)

/**
 * The oblast names by package id, which is the ISO 3166-2 code. The server's
 * list carries the same names; this copy names the maps on the phone while the
 * list is out of reach. `OblastNamesTest` holds it to the catalogue.
 */
internal object OblastNames {
    private val NAMES =
        mapOf(
            "ua-05" to OblastName("Vinnytsia Oblast", "Вінницька область"),
            "ua-07" to OblastName("Volyn Oblast", "Волинська область"),
            "ua-09" to OblastName("Luhansk Oblast", "Луганська область"),
            "ua-12" to OblastName("Dnipropetrovsk Oblast", "Дніпропетровська область"),
            "ua-14" to OblastName("Donetsk Oblast", "Донецька область"),
            "ua-18" to OblastName("Zhytomyr Oblast", "Житомирська область"),
            "ua-21" to OblastName("Zakarpattia Oblast", "Закарпатська область"),
            "ua-23" to OblastName("Zaporizhia Oblast", "Запорізька область"),
            "ua-26" to OblastName("Ivano-Frankivsk Oblast", "Івано-Франківська область"),
            "ua-32" to OblastName("Kyiv Oblast", "Київська область"),
            "ua-35" to OblastName("Kirovohrad Oblast", "Кіровоградська область"),
            "ua-43" to OblastName("Autonomous Republic of Crimea", "Автономна Республіка Крим"),
            "ua-46" to OblastName("Lviv Oblast", "Львівська область"),
            "ua-48" to OblastName("Mykolaiv Oblast", "Миколаївська область"),
            "ua-51" to OblastName("Odesa Oblast", "Одеська область"),
            "ua-53" to OblastName("Poltava Oblast", "Полтавська область"),
            "ua-56" to OblastName("Rivne Oblast", "Рівненська область"),
            "ua-59" to OblastName("Sumy Oblast", "Сумська область"),
            "ua-61" to OblastName("Ternopil Oblast", "Тернопільська область"),
            "ua-63" to OblastName("Kharkiv Oblast", "Харківська область"),
            "ua-65" to OblastName("Kherson Oblast", "Херсонська область"),
            "ua-68" to OblastName("Khmelnytskyi Oblast", "Хмельницька область"),
            "ua-71" to OblastName("Cherkasy Oblast", "Черкаська область"),
            "ua-74" to OblastName("Chernihiv Oblast", "Чернігівська область"),
            "ua-77" to OblastName("Chernivtsi Oblast", "Чернівецька область"),
        )

    fun of(region: String): OblastName? = NAMES[region]
}
