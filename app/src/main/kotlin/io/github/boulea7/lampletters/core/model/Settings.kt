package io.github.boulea7.lampletters.core.model

/** UI language tags. The app defaults to Simplified Chinese. */
enum class LocaleTag {
    ZH_CN,
    EN_US,
}

/**
 * Season themes. [AUTO] resolves to the calendar season of the device month
 * (no location, no network); the other four are manual overrides persisted in
 * settings. Month mapping follows SPEC 4.2: spring 3-5, summer 6-8,
 * autumn 9-11, winter 12-2.
 */
enum class Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER,
    AUTO,
}

/**
 * All user preferences. Persisted by the Android layer in
 * `SharedPreferences("lamp_letters_settings")`; the core only owns the model,
 * range normalization (`AppSettingsRules.normalized`) and the typed key map
 * (`SettingsPrefs`) used by that adapter.
 *
 * [readingFontScale] maps onto the reader base size of 22sp
 * (`ReadingTypography.fontSizeSp`); the reader toolbar steps the absolute sp
 * size by 2 within 18..34 and writes the scale back.
 */
data class AppSettings(
    val locale: LocaleTag = LocaleTag.ZH_CN,
    val reduceTransparency: Boolean = false,
    val readingFontScale: Float = 1.0f,
    val lineSpacing: Float = 1.8f,
    val lampBrightness: Float = 0.8f,
    val lampColorTempK: Int = 2700,
    val season: Season = Season.AUTO,
    val hapticsEnabled: Boolean = true,
    val audioEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val onboardingDone: Boolean = false,
)
