package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.model.LocaleTag
import io.github.boulea7.lampletters.core.model.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypographyLampSettingsTest {
    // ---- typography -----------------------------------------------------

    @Test
    fun fontSizeClampsTo18To34AndStepsBy2() {
        assertEquals(18f, ReadingTypography.clampFontSizeSp(10f))
        assertEquals(34f, ReadingTypography.clampFontSizeSp(100f))
        assertEquals(22f, ReadingTypography.clampFontSizeSp(22f))
        assertEquals(24f, ReadingTypography.stepFontSizeSp(22f, +1))
        assertEquals(20f, ReadingTypography.stepFontSizeSp(22f, -1))
        assertEquals(34f, ReadingTypography.stepFontSizeSp(34f, +1))
        assertEquals(18f, ReadingTypography.stepFontSizeSp(18f, -1))
    }

    @Test
    fun defaultSettingsMapTo22spAnd1_8LineSpacing() {
        val defaults = AppSettings()
        assertEquals(22f, ReadingTypography.fontSizeSp(defaults), 0.001f)
        assertEquals(1.8f, defaults.lineSpacing, 0.001f)
    }

    @Test
    fun fontScaleRoundTripsThroughAbsoluteSp() {
        val at30 = ReadingTypography.withFontSizeSp(AppSettings(), 30f)
        assertEquals(30f, ReadingTypography.fontSizeSp(at30), 0.01f)
        val at18 = ReadingTypography.withFontSizeSp(AppSettings(), 18f)
        assertEquals(18f, ReadingTypography.fontSizeSp(at18), 0.01f)
        val at34 = ReadingTypography.withFontSizeSp(AppSettings(), 34f)
        assertEquals(34f, ReadingTypography.fontSizeSp(at34), 0.01f)
    }

    @Test
    fun lineSpacingStepsAndClampsWithOneDecimalSnap() {
        assertEquals(1.9f, ReadingTypography.stepLineSpacing(1.8f, +1), 0.0001f)
        assertEquals(1.7f, ReadingTypography.stepLineSpacing(1.8f, -1), 0.0001f)
        assertEquals(2.2f, ReadingTypography.stepLineSpacing(2.2f, +1), 0.0001f)
        assertEquals(1.5f, ReadingTypography.stepLineSpacing(1.5f, -1), 0.0001f)
        assertEquals(2.2f, ReadingTypography.clampLineSpacing(2.25f), 0.0001f)
    }

    // ---- lamp -----------------------------------------------------------

    @Test
    fun brightnessAndColorTempClamp() {
        assertEquals(0f, LampRules.clampBrightness(-0.5f))
        assertEquals(1f, LampRules.clampBrightness(2f))
        assertEquals(0.8f, LampRules.clampBrightness(0.8f))
        assertEquals(2200, LampRules.clampColorTempK(1000))
        assertEquals(4000, LampRules.clampColorTempK(9000))
        assertEquals(2700, LampRules.clampColorTempK(2700))
    }

    @Test
    fun lampColorInterpolatesBetweenLockedEndpoints() {
        assertEquals(LampRules.WARM_ORANGE, LampRules.lampColor(2200))
        assertEquals("#FFB26B", LampRules.lampColor(2200).toHexRgb())
        assertEquals(LampRules.NEUTRAL_WARM_WHITE, LampRules.lampColor(4000))
        assertEquals("#FFE7C6", LampRules.lampColor(4000).toHexRgb())

        val mid = LampRules.lampColor(3100)
        assertEquals(255, mid.r)
        assertEquals(205, mid.g) // (178 + 231) / 2 rounded
        assertEquals(153, mid.b) // (107 + 198) / 2 rounded
    }

    @Test
    fun glowMappingIsMonotonicAndBounded() {
        assertEquals(0.22f, LampRules.haloAlpha(0f), 0.001f)
        assertEquals(0.80f, LampRules.haloAlpha(1f), 0.001f)
        val at80 = LampRules.haloAlpha(0.8f)
        assertTrue(at80 > LampRules.haloAlpha(0.2f))
        assertEquals(1.3f, LampRules.haloRadiusFactor(1f), 0.001f)
        assertEquals(0.7f, LampRules.haloRadiusFactor(0f), 0.001f)
    }

    // ---- settings normalization + prefs map -----------------------------

    @Test
    fun normalizeClampsOutOfRangePersistedValues() {
        val normalized = AppSettingsRules.normalize(
            AppSettings(
                readingFontScale = 9f,
                lineSpacing = 9f,
                lampBrightness = -3f,
                lampColorTempK = 50_000,
            ),
        )
        assertEquals(ReadingTypography.MAX_FONT_SCALE, normalized.readingFontScale, 0.0001f)
        assertEquals(2.2f, normalized.lineSpacing, 0.0001f)
        assertEquals(0f, normalized.lampBrightness, 0.0001f)
        assertEquals(4000, normalized.lampColorTempK)
    }

    @Test
    fun prefsMapRoundTripsDefaults() {
        val defaults = AppSettings()
        val restored = SettingsPrefs.fromMap(SettingsPrefs.toMap(defaults))
        assertEquals(defaults, restored)
        assertEquals(LocaleTag.ZH_CN, restored.locale)
        assertEquals(Season.AUTO, restored.season)
        assertTrue(restored.hapticsEnabled && restored.audioEnabled)
    }

    @Test
    fun prefsMapCoercesTypesAndFallsBackOnUnknownEnums() {
        val restored = SettingsPrefs.fromMap(
            mapOf(
                SettingsPrefs.KEY_LOCALE to "EN_US",
                SettingsPrefs.KEY_SEASON to "NOT_A_SEASON",
                SettingsPrefs.KEY_LAMP_BRIGHTNESS to 5.0, // Double from some prefs bridge
                SettingsPrefs.KEY_LAMP_COLOR_TEMP_K to "3000",
                SettingsPrefs.KEY_ONBOARDING_DONE to true,
                SettingsPrefs.KEY_REDUCE_MOTION to "yes", // wrong type -> default false
            ),
        )
        assertEquals(LocaleTag.EN_US, restored.locale)
        assertEquals(Season.AUTO, restored.season)
        assertEquals(1f, restored.lampBrightness, 0.0001f) // clamped from 5
        assertEquals(3000, restored.lampColorTempK)
        assertTrue(restored.onboardingDone)
        assertEquals(false, restored.reduceMotion)
    }

    @Test
    fun emptyPrefsMapRestoresAllDefaults() {
        assertEquals(AppSettings(), SettingsPrefs.fromMap(emptyMap<String, Any?>()))
    }
}
