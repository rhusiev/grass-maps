package nl.r1a.grassmaps.core.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.BuiltInProfiles
import nl.r1a.grassmaps.plugin.api.model.ProfileId
import nl.r1a.grassmaps.plugin.api.service.ProfileSettingsGroup
import nl.r1a.grassmaps.plugin.api.service.ProfileValueStore
import nl.r1a.grassmaps.plugin.api.service.ProfileValues
import nl.r1a.grassmaps.plugin.api.service.withKnownValues
import java.time.Clock
import java.util.Locale

/** The app theme of the shell: follow the phone, or pin light or dark. */
enum class AppThemeChoice(
    val wire: String,
) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun of(value: String?): AppThemeChoice = entries.firstOrNull { it.wire == value } ?: SYSTEM
    }
}

/** How the map decides its night variant: with the shell, or by the sun. */
enum class NightMapMode(
    val wire: String,
) {
    FOLLOW_SYSTEM("follow_system"),
    BY_SUN("by_sun"),
    ;

    companion object {
        fun of(value: String?): NightMapMode = entries.firstOrNull { it.wire == value } ?: FOLLOW_SYSTEM
    }
}

/** The in-app UI language; SYSTEM keeps the phone's locale. */
enum class UiLanguage(
    val wire: String,
    val localeTag: String?,
) {
    SYSTEM("system", null),
    ENGLISH("en", "en"),
    ENGLISH_UK("en_GB", "en-GB"),
    UKRAINIAN("uk", "uk"),
    ;

    companion object {
        fun of(value: String?): UiLanguage = entries.firstOrNull { it.wire == value } ?: SYSTEM
    }
}

/** The six screen rows (T-0111). Each profile has its own, except [language], which the whole app shares. */
data class ScreenSettingsValues(
    val appTheme: AppThemeChoice = AppThemeChoice.SYSTEM,
    val nightMap: NightMapMode = NightMapMode.FOLLOW_SYSTEM,
    val keepScreenOn: Boolean = false,
    val animationsEnabled: Boolean = true,
    val language: UiLanguage = UiLanguage.SYSTEM,
) {
    /** Only the non-default rows, so an untouched profile stores nothing. */
    fun asStoredValues(): Map<String, String> =
        buildMap {
            if (appTheme != AppThemeChoice.SYSTEM) put(ScreenSettings.APP_THEME_KEY, appTheme.wire)
            if (nightMap != NightMapMode.FOLLOW_SYSTEM) put(ScreenSettings.NIGHT_MAP_KEY, nightMap.wire)
            if (keepScreenOn) put(ScreenSettings.KEEP_SCREEN_ON_KEY, "true")
            if (!animationsEnabled) put(ScreenSettings.ANIMATIONS_KEY, "false")
            if (language != UiLanguage.SYSTEM) put(ScreenSettings.LANGUAGE_KEY, language.wire)
        }
}

/** The two dark flags one screen needs: one for the shell, one for the map. */
data class ThemeDecision(
    val shellDark: Boolean,
    val mapDark: Boolean,
)

/**
 * Resolves the six choices into the two dark flags the UI draws with (T-0111).
 *
 * A capture's [pin] wins over every stored choice, which is the existing debug
 * contract (`IS_DARK_THEME`). The map follows the shell, so a dark app never
 * shows a bright map. BY_SUN lets the sun decide instead, so a light shell can
 * show a night map. It needs sun times for the current location and falls back
 * to the shell when no fix or no sun data exists.
 */
fun resolveTheme(
    values: ScreenSettingsValues,
    systemDark: Boolean,
    pin: Boolean?,
    sunTimes: SunTimes?,
    clock: Clock,
): ThemeDecision {
    val shellDark =
        pin ?: when (values.appTheme) {
            AppThemeChoice.SYSTEM -> systemDark
            AppThemeChoice.LIGHT -> false
            AppThemeChoice.DARK -> true
        }
    val mapDark =
        pin ?: when (values.nightMap) {
            NightMapMode.FOLLOW_SYSTEM -> shellDark
            NightMapMode.BY_SUN -> sunTimes?.isNight(clock.instant()) ?: shellDark
        }
    return ThemeDecision(shellDark, mapDark)
}

/** The Locale a chosen UI language resolves to, independent of the phone's locale. */
fun uiLocale(
    language: UiLanguage,
    systemLocale: Locale,
): Locale = language.localeTag?.let(Locale::forLanguageTag) ?: systemLocale

/**
 * What the settings page shows; it holds no state and never writes a store.
 * [sunSummary] is null when no sunset time is available, not a sentinel string.
 */
data class ScreenSettingsPageState(
    val values: ScreenSettingsValues,
    val systemDark: Boolean,
    val profileLabel: String,
    val sunSummary: String?,
)

/**
 * The screen settings of T-0111. Six rows live in one versioned per-profile
 * file, so profile copy, reset and undo cover them with the other stores
 * (T-0603). Construction reads the file, so resolve the store off Main.
 *
 * The language is the exception: a change of profile must not change the words
 * on the screen. The file holds it under [LANGUAGE_HOME], and profile copy and
 * reset leave it alone. A file from a build that kept one language per profile
 * gives the language of [LANGUAGE_HOME], or else of the first profile with one.
 */
class ScreenSettings(
    private val store: ProfileValueStore? = null,
    initialProfile: ProfileId = BuiltInProfiles.WALK,
) : ProfileSettingsGroup {
    override val id: String = ID

    private var values: ProfileValues = emptyMap()
    private var isLoaded = false
    private var activeProfile: ProfileId = initialProfile
    private val activeState = MutableStateFlow(ScreenSettingsValues())

    /** The values of the active profile that the screen and the theme read. */
    val active: StateFlow<ScreenSettingsValues> = activeState.asStateFlow()

    init {
        load()
    }

    /** Reads the store. A failure leaves every profile at the defaults. */
    @Synchronized
    fun load(): Outcome<Unit> {
        val read = store?.read() ?: Outcome.Success(emptyMap())
        return when (read) {
            is Outcome.Success -> {
                values = read.value
                isLoaded = true
                activeState.value = valuesOf(activeProfile)
                Outcome.Success(Unit)
            }

            is Outcome.Failure -> {
                values = emptyMap()
                isLoaded = false
                activeState.value = ScreenSettingsValues()
                read
            }
        }
    }

    fun current(): ScreenSettingsValues = active.value

    /** The values of [profile]; the defaults when the user never chose a row. */
    @Synchronized
    fun forProfile(profile: ProfileId): ScreenSettingsValues = valuesOf(profile)

    /** Makes [profile]'s values the published ones, with the other stores in the same switch. */
    @Synchronized
    fun activate(profile: ProfileId) {
        activeProfile = profile
        activeState.value = valuesOf(profile)
    }

    /** Writes one row's [value] for the active profile and returns when the file holds it. */
    fun set(
        key: String,
        value: String,
    ): Outcome<Unit> = set(activeProfile, key, value)

    /**
     * Writes one row's [value] for [profile] and leaves every other profile
     * untouched. The language goes to the whole app, whatever the [profile].
     */
    @Synchronized
    fun set(
        profile: ProfileId,
        key: String,
        value: String,
    ): Outcome<Unit> {
        if (key !in KNOWN_KEYS) {
            return Outcome.Failure(nl.r1a.grassmaps.plugin.api.error.AppError.InvalidInput)
        }
        if (!isLoaded) {
            val read = load()
            if (read is Outcome.Failure) return read
        }
        val next =
            if (key == LANGUAGE_KEY) {
                values.withLanguage(UiLanguage.of(value))
            } else {
                values.withKnownValues(profile, PROFILE_KEYS, profileRows(values[profile].orEmpty() + (key to value)))
            }
        return write(next)
    }

    /** The rows of [profile] that a copy or a reset carries, so without the language. */
    override fun read(profile: ProfileId): Map<String, String> = profileRows(values[profile])

    override fun replace(
        profile: ProfileId,
        values: Map<String, String>,
    ): Outcome<Unit> {
        val stored = PROFILE_KEYS.associateWith { key -> values[key].orEmpty() }.filterValues { it.isNotEmpty() }
        if (!isLoaded) {
            val read = load()
            if (read is Outcome.Failure) return read
        }
        return write(this.values.withKnownValues(profile, PROFILE_KEYS, stored))
    }

    private fun write(next: ProfileValues): Outcome<Unit> {
        val written = store?.write(next) ?: Outcome.Success(Unit)
        if (written is Outcome.Success) {
            values = next
            activeState.value = valuesOf(activeProfile)
        }
        return written
    }

    private fun valuesOf(profile: ProfileId): ScreenSettingsValues = decode(values[profile]).copy(language = appLanguage())

    private fun appLanguage(): UiLanguage =
        UiLanguage.of(values[LANGUAGE_HOME]?.get(LANGUAGE_KEY) ?: values.values.firstNotNullOfOrNull { it[LANGUAGE_KEY] })

    /** Removes the languages an older build stored for other profiles, so none of them can return. */
    private fun ProfileValues.withLanguage(language: UiLanguage): ProfileValues {
        val others = mapValues { (_, rows) -> rows - LANGUAGE_KEY }
        if (language == UiLanguage.SYSTEM) return others
        return others + (LANGUAGE_HOME to others[LANGUAGE_HOME].orEmpty() + (LANGUAGE_KEY to language.wire))
    }

    companion object {
        const val ID = "screens"
        const val SCHEMA_VERSION = 1
        const val ERROR_ID = "core.services.screen_settings"

        const val APP_THEME_KEY = "app_theme"
        const val NIGHT_MAP_KEY = "night_map"
        const val KEEP_SCREEN_ON_KEY = "keep_screen_on"
        const val ANIMATIONS_KEY = "animations"
        const val LANGUAGE_KEY = "language"

        /** The profile entry that holds the language of the app. Walk is built in, so the entry always has a profile. */
        private val LANGUAGE_HOME = BuiltInProfiles.WALK

        private val PROFILE_KEYS = setOf(APP_THEME_KEY, NIGHT_MAP_KEY, KEEP_SCREEN_ON_KEY, ANIMATIONS_KEY)
        private val KNOWN_KEYS = PROFILE_KEYS + LANGUAGE_KEY

        private fun profileRows(rows: Map<String, String>?): Map<String, String> = decode(rows).asStoredValues() - LANGUAGE_KEY

        /** Opens the per-profile store; no legacy app-wide file exists for these rows. */
        fun open(file: java.io.File): ScreenSettings =
            ScreenSettings(
                ProfileValueFile(file = file, schemaVersion = SCHEMA_VERSION, errorId = ERROR_ID),
            )

        private fun decode(values: Map<String, String>?): ScreenSettingsValues {
            if (values == null) return ScreenSettingsValues()
            return ScreenSettingsValues(
                appTheme = AppThemeChoice.of(values[APP_THEME_KEY]),
                nightMap = NightMapMode.of(values[NIGHT_MAP_KEY]),
                keepScreenOn = values[KEEP_SCREEN_ON_KEY].toBoolean(),
                animationsEnabled = values[ANIMATIONS_KEY]?.toBoolean() != false,
                language = UiLanguage.of(values[LANGUAGE_KEY]),
            )
        }
    }
}
