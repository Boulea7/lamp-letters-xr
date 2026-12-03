package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Season
import kotlin.math.roundToInt

/**
 * Reader typography rules (SPEC 4.3 / 6.4): serif letter body defaults to
 * 22sp, adjustable 18-34sp in 2sp steps; line spacing defaults to 1.8 and
 * ranges 1.5-2.2.
 */
object ReadingTypography {
    const val DEFAULT_FONT_SIZE_SP = 22f
    const val MIN_FONT_SIZE_SP = 18f
    const val MAX_FONT_SIZE_SP = 34f
    const val FONT_STEP_SP = 2f

    const val DEFAULT_LINE_SPACING = 1.8f
    const val MIN_LINE_SPACING = 1.5f
    const val MAX_LINE_SPACING = 2.2f
    const val LINE_STEP = 0.1f

    /** Scale range corresponding to the absolute sp range against the 22sp base. */
    val MIN_FONT_SCALE: Float = MIN_FONT_SIZE_SP / DEFAULT_FONT_SIZE_SP
    val MAX_FONT_SCALE: Float = MAX_FONT_SIZE_SP / DEFAULT_FONT_SIZE_SP

    fun clampFontSizeSp(sp: Float): Float = sp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)

    fun clampFontScale(scale: Float): Float = scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)

    fun clampLineSpacing(value: Float): Float =
        (value.coerceIn(MIN_LINE_SPACING, MAX_LINE_SPACING) * 10f).roundToInt() / 10f

    /** Maps the persisted scale to the actual reader font size in sp. */
    fun fontSizeSp(settings: AppSettings): Float =
        clampFontSizeSp(DEFAULT_FONT_SIZE_SP * clampFontScale(settings.readingFontScale))

    /** Returns settings with the scale matching an absolute sp size. */
    fun withFontSizeSp(settings: AppSettings, sp: Float): AppSettings =
        settings.copy(readingFontScale = clampFontSizeSp(sp) / DEFAULT_FONT_SIZE_SP)

    /** A-/A+ toolbar step; [deltaSteps] is -1 or +1 (each step is 2sp). */
    fun stepFontSizeSp(currentSp: Float, deltaSteps: Int): Float =
        clampFontSizeSp(currentSp + deltaSteps * FONT_STEP_SP)

    /** Line-spacing +/- step, snapped to one decimal to avoid float drift. */
    fun stepLineSpacing(current: Float, deltaSteps: Int): Float =
        clampLineSpacing(current + deltaSteps * LINE_STEP)
}

/**
 * Desk lamp rules (SPEC 4.2): brightness 0-1 (default 0.8), color temperature
 * 2200-4000K (default 2700K). Lamp color is a linear sRGB interpolation between
 * the two locked endpoint colors: 2200K warm orange #FFB26B and 4000K neutral
 * warm white #FFE7C6.
 */
object LampRules {
    const val MIN_BRIGHTNESS = 0f
    const val MAX_BRIGHTNESS = 1f
    const val DEFAULT_BRIGHTNESS = 0.8f

    const val MIN_COLOR_TEMP_K = 2_200
    const val MAX_COLOR_TEMP_K = 4_000
    const val DEFAULT_COLOR_TEMP_K = 2_700

    val WARM_ORANGE: LampColor = LampColor(0xFF, 0xB2, 0x6B) // #FFB26B
    val NEUTRAL_WARM_WHITE: LampColor = LampColor(0xFF, 0xE7, 0xC6) // #FFE7C6

    fun clampBrightness(value: Float): Float = value.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)

    fun clampColorTempK(value: Int): Int = value.coerceIn(MIN_COLOR_TEMP_K, MAX_COLOR_TEMP_K)

    /** Interpolated lamp color for a color temperature, clamped to the slider range. */
    fun lampColor(colorTempK: Int): LampColor {
        val t = (clampColorTempK(colorTempK) - MIN_COLOR_TEMP_K).toFloat() /
            (MAX_COLOR_TEMP_K - MIN_COLOR_TEMP_K)
        return lerp(WARM_ORANGE, NEUTRAL_WARM_WHITE, t)
    }

    /** Halo alpha multiplier for the radial glow under the shade (presentation mapping). */
    fun haloAlpha(brightness: Float): Float = 0.22f + 0.58f * clampBrightness(brightness)

    /** Halo radius factor relative to the base glow radius. */
    fun haloRadiusFactor(brightness: Float): Float = 0.70f + 0.60f * clampBrightness(brightness)

    private fun lerp(from: LampColor, to: LampColor, t: Float): LampColor = LampColor(
        r = (from.r + (to.r - from.r) * t).roundToInt().coerceIn(0, 255),
        g = (from.g + (to.g - from.g) * t).roundToInt().coerceIn(0, 255),
        b = (from.b + (to.b - from.b) * t).roundToInt().coerceIn(0, 255),
    )
}

/** Simple sRGB color value independent of Android `android.graphics.Color`. */
data class LampColor(val r: Int, val g: Int, val b: Int) {
    fun toArgb(alpha: Int = 0xFF): Int =
        (alpha.coerceIn(0, 255) shl 24) or (r shl 16) or (g shl 8) or b

    fun toHexRgb(): String = "#%02X%02X%02X".format(r, g, b)
}

/**
 * Normalizes persisted settings into valid ranges and safe enum values. Applied
 * after restoring SharedPreferences/JSON so hand-edited or older values can
 * never drive out-of-range sliders or colors.
 */
object AppSettingsRules {
    fun normalize(settings: AppSettings): AppSettings = settings.copy(
        locale = settings.locale,
        season = settings.season,
        readingFontScale = ReadingTypography.clampFontScale(settings.readingFontScale),
        lineSpacing = ReadingTypography.clampLineSpacing(settings.lineSpacing),
        lampBrightness = LampRules.clampBrightness(settings.lampBrightness),
        lampColorTempK = LampRules.clampColorTempK(settings.lampColorTempK),
    )
}

/**
 * Typed SharedPreferences key map for `lamp_letters_settings`. The Android
 * adapter reads/writes these keys with the matching typed `get*`/`put*`
 * calls; the map conversion keeps the mapping unit-testable in pure JVM.
 */
object SettingsPrefs {
    const val PREFS_NAME = "lamp_letters_settings"

    const val KEY_LOCALE = "locale"
    const val KEY_REDUCE_TRANSPARENCY = "reduce_transparency"
    const val KEY_READING_FONT_SCALE = "reading_font_scale"
    const val KEY_LINE_SPACING = "line_spacing"
    const val KEY_LAMP_BRIGHTNESS = "lamp_brightness"
    const val KEY_LAMP_COLOR_TEMP_K = "lamp_color_temp_k"
    const val KEY_SEASON = "season"
    const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    const val KEY_AUDIO_ENABLED = "audio_enabled"
    const val KEY_REDUCE_MOTION = "reduce_motion"
    const val KEY_ONBOARDING_DONE = "onboarding_done"

    fun toMap(settings: AppSettings): Map<String, Any> = mapOf(
        KEY_LOCALE to settings.locale.name,
        KEY_REDUCE_TRANSPARENCY to settings.reduceTransparency,
        KEY_READING_FONT_SCALE to settings.readingFontScale,
        KEY_LINE_SPACING to settings.lineSpacing,
        KEY_LAMP_BRIGHTNESS to settings.lampBrightness,
        KEY_LAMP_COLOR_TEMP_K to settings.lampColorTempK,
        KEY_SEASON to settings.season.name,
        KEY_HAPTICS_ENABLED to settings.hapticsEnabled,
        KEY_AUDIO_ENABLED to settings.audioEnabled,
        KEY_REDUCE_MOTION to settings.reduceMotion,
        KEY_ONBOARDING_DONE to settings.onboardingDone,
    )

    /**
     * Reconstructs settings from a generic preference map. Missing keys take
     * defaults; wrong types and unknown enum names fall back to defaults rather
     * than crashing, then [AppSettingsRules.normalize] clamps numeric ranges.
     */
    fun fromMap(map: Map<String, *>): AppSettings {
        val defaults = AppSettings()
        val locale = runCatching {
            map[KEY_LOCALE]?.toString()?.let { LocaleTag.valueOf(it) }
        }.getOrNull() ?: defaults.locale
        val season = runCatching {
            map[KEY_SEASON]?.toString()?.let { Season.valueOf(it) }
        }.getOrNull() ?: defaults.season
        return AppSettings(
            locale = locale,
            reduceTransparency = bool(map[KEY_REDUCE_TRANSPARENCY], defaults.reduceTransparency),
            readingFontScale = float(map[KEY_READING_FONT_SCALE], defaults.readingFontScale),
            lineSpacing = float(map[KEY_LINE_SPACING], defaults.lineSpacing),
            lampBrightness = float(map[KEY_LAMP_BRIGHTNESS], defaults.lampBrightness),
            lampColorTempK = int(map[KEY_LAMP_COLOR_TEMP_K], defaults.lampColorTempK),
            season = season,
            hapticsEnabled = bool(map[KEY_HAPTICS_ENABLED], defaults.hapticsEnabled),
            audioEnabled = bool(map[KEY_AUDIO_ENABLED], defaults.audioEnabled),
            reduceMotion = bool(map[KEY_REDUCE_MOTION], defaults.reduceMotion),
            onboardingDone = bool(map[KEY_ONBOARDING_DONE], defaults.onboardingDone),
        ).let(AppSettingsRules::normalize)
    }

    private fun bool(value: Any?, default: Boolean): Boolean = when (value) {
        is Boolean -> value
        else -> default
    }

    private fun float(value: Any?, default: Float): Float = when (value) {
        is Float -> value
        is Number -> value.toFloat()
        is String -> value.toFloatOrNull() ?: default
        else -> default
    }

    private fun int(value: Any?, default: Int): Int = when (value) {
        is Int -> value
        is Number -> value.toInt()
        is String -> value.toIntOrNull() ?: default
        else -> default
    }
}
